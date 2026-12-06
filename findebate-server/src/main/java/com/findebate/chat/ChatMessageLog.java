package com.findebate.chat;

import com.findebate.common.json.JsonCodec;
import com.findebate.mapper.ChatMessageMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 待落库消息队列：每条消息先写 Redis List，由定时任务批量搬入 MySQL。
 *
 * <p>会话内序号在入队时分配，落库依赖 (session_id, seq) 唯一键做幂等。</p>
 */
@Slf4j
@Component
public class ChatMessageLog {

    /**
     * 消息队列 key 前缀。
     */
    private static final String LOG_PREFIX = "chat:log:";

    /**
     * 序号 key 前缀。
     */
    private static final String SEQ_PREFIX = "chat:seq:";

    /**
     * 待落库会话集合，与 RedisChatMemoryStore 共用同一个 key。
     */
    private static final String DIRTY_KEY = "chat:dirty";

    /**
     * 会话内累积引用的报告 id。
     */
    private static final String REFS_PREFIX = "chat:refs:";

    /**
     * 会话内最多累积的报告数。
     */
    private static final int MAX_CACHED_REPORTS = 5;

    /**
     * 引用缓存有效期。
     */
    private static final java.time.Duration REFS_TTL = java.time.Duration.ofDays(7);

    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private JsonCodec jsonCodec;
    @Resource
    private ChatMessageMapper chatMessageMapper;

    /**
     * 追加一条待落库消息。
     *
     * @param sessionId 会话主键
     * @param role      user 或 assistant
     * @param content   正文
     * @param referIds  引用的报告 id，逗号分隔，可为空
     * @param tokenUsed 本条用量
     */
    public void append(Long sessionId, String role, String content, String referIds, int tokenUsed) {
        long seq = nextSeq(sessionId);
        LogEntry entry = new LogEntry(seq, role, content, referIds == null ? "" : referIds, tokenUsed);
        stringRedisTemplate.opsForList().rightPush(LOG_PREFIX + sessionId, jsonCodec.toJson(entry));
        //入队即标脏，避免只更新记忆的会话被漏掉
        stringRedisTemplate.opsForSet().add(DIRTY_KEY, String.valueOf(sessionId));
    }

    /**
     * 取当前待落库消息快照。
     *
     * @param sessionId 会话主键
     * @return 消息列表，按入队顺序
     */
    public List<LogEntry> snapshot(Long sessionId) {
        List<String> rows = stringRedisTemplate.opsForList().range(LOG_PREFIX + sessionId, 0, -1);
        List<LogEntry> entries = new ArrayList<>();
        if (rows == null) {
            return entries;
        }
        for (String row : rows) {
            try {
                entries.add(jsonCodec.parse(row, LogEntry.class));
            } catch (RuntimeException e) {
                log.warn("待落库消息解析失败，sessionId={}，reason={}", sessionId, e.getMessage());
            }
        }
        return entries;
    }

    /**
     * 待落库消息条数。
     *
     * @param sessionId 会话主键
     * @return 条数
     */
    public long size(Long sessionId) {
        Long size = stringRedisTemplate.opsForList().size(LOG_PREFIX + sessionId);
        return size == null ? 0 : size;
    }

    /**
     * 裁剪已落库的消息。
     *
     * @param sessionId 会话主键
     * @param count     已落库条数
     */
    public void trim(Long sessionId, int count) {
        if (count > 0) {
            stringRedisTemplate.opsForList().trim(LOG_PREFIX + sessionId, count, -1);
        }
    }

    /**
     * 清空待落库队列。
     *
     * @param sessionId 会话主键
     */
    public void clear(Long sessionId) {
        stringRedisTemplate.delete(LOG_PREFIX + sessionId);
        stringRedisTemplate.delete(SEQ_PREFIX + sessionId);
        stringRedisTemplate.delete(REFS_PREFIX + sessionId);
    }

    /**
     * 把本次引用的报告并入会话集合，新报告排在最后，重复的移到末尾。
     *
     * @param sessionId 会话主键
     * @param referIds  逗号分隔的报告 id
     */
    public void addRefers(Long sessionId, String referIds) {
        List<Long> merged = new ArrayList<>(lastRefers(sessionId));
        for (Long id : parseRefers(referIds)) {
            merged.remove(id);
            merged.add(id);
        }
        //只保留最近若干份，避免材料无限膨胀
        if (merged.size() > MAX_CACHED_REPORTS) {
            merged = new ArrayList<>(merged.subList(merged.size() - MAX_CACHED_REPORTS, merged.size()));
        }
        if (merged.isEmpty()) {
            return;
        }
        List<String> parts = merged.stream().map(String::valueOf).toList();
        stringRedisTemplate.opsForValue().set(REFS_PREFIX + sessionId, String.join(",", parts), REFS_TTL);
    }

    /**
     * 读取会话内累积引用的报告。
     *
     * @param sessionId 会话主键
     * @return 报告 id 列表，没有时返回空
     */
    public List<Long> lastRefers(Long sessionId) {
        String value = stringRedisTemplate.opsForValue().get(REFS_PREFIX + sessionId);
        return parseRefers(value);
    }

    /**
     * 解析逗号分隔的报告 id。
     *
     * @param value 文本
     * @return 报告 id 列表
     */
    public List<Long> parseRefers(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        for (String part : value.split(",")) {
            try {
                ids.add(Long.parseLong(part.trim()));
            } catch (NumberFormatException ignored) {
                //忽略非法片段
            }
        }
        return ids;
    }

    /**
     * 分配会话内序号，Redis 序号缺失时以数据库已有条数为基准。
     *
     * @param sessionId 会话主键
     * @return 新序号
     */
    private long nextSeq(Long sessionId) {
        Long value = stringRedisTemplate.opsForValue().increment(SEQ_PREFIX + sessionId);
        if (value == null) {
            return 1;
        }
        //序号 key 刚重建时，用库里已有条数校正，避免与历史消息撞唯一键
        if (value == 1L) {
            int base = chatMessageMapper.selectMaxSeq(sessionId);
            if (base > 0) {
                value = (long) base + 1;
                stringRedisTemplate.opsForValue().set(SEQ_PREFIX + sessionId, String.valueOf(value));
            }
        }
        return value;
    }

    /**
     * 把序号重置到指定值，用于会话恢复后与新库对齐。
     *
     * @param sessionId 会话主键
     * @param base      已有最大序号
     */
    public void resetSeq(Long sessionId, long base) {
        stringRedisTemplate.opsForValue().set(SEQ_PREFIX + sessionId, String.valueOf(base));
    }

    /**
     * 待落库消息。
     *
     * @param seq       会话内序号
     * @param role      角色
     * @param content   正文
     * @param referIds  引用报告 id
     * @param tokenUsed 本条用量
     */
    public record LogEntry(long seq, String role, String content, String referIds, int tokenUsed) {
    }
}
