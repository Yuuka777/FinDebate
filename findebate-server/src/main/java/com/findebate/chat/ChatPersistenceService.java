package com.findebate.chat;

import com.findebate.mapper.ChatMessageMapper;
import com.findebate.mapper.ChatSessionMapper;
import com.findebate.model.entity.ChatMessage;
import com.findebate.model.entity.ChatSession;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.ChatMemory;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 对话落库：把 Redis 中的待落库队列批量写入 MySQL，并回写会话统计。
 */
@Slf4j
@Component
public class ChatPersistenceService {

    /**
     * 正在落库的会话，避免定时任务与主动落库重入。
     */
    private final Set<Long> flushing = ConcurrentHashMap.newKeySet();

    @Resource
    private ChatMessageLog chatMessageLog;
    @Resource
    private ChatMessageMapper chatMessageMapper;
    @Resource
    private ChatSessionMapper chatSessionMapper;
    @Resource
    private ChatMemoryFactory chatMemoryFactory;
    @Resource
    private RedisChatMemoryStore redisChatMemoryStore;

    /**
     * 落库指定会话的待写消息。
     *
     * @param sessionId 会话主键
     */
    public void persist(Long sessionId) {
        if (!flushing.add(sessionId)) {
            return;
        }
        try {
            List<ChatMessageLog.LogEntry> entries = chatMessageLog.snapshot(sessionId);
            for (ChatMessageLog.LogEntry entry : entries) {
                chatMessageMapper.insertIgnore(toEntity(sessionId, entry));
            }
            //只裁剪已落库的部分，落库期间新入队的消息保留
            chatMessageLog.trim(sessionId, entries.size());
            refreshStats(sessionId);
            //队列还有剩余说明落库期间又有新消息入队，保留脏标记等下一轮
            if (chatMessageLog.size(sessionId) == 0) {
                redisChatMemoryStore.clearDirty(String.valueOf(sessionId));
            }
        } catch (RuntimeException e) {
            //保留脏标记，下一轮定时任务重试
            log.warn("对话落库失败，sessionId={}，reason={}", sessionId, e.getMessage());
        } finally {
            flushing.remove(sessionId);
        }
    }

    /**
     * Redis 记忆缺失时，用数据库最近消息重建。
     *
     * @param sessionId 会话主键
     */
    public void rebuildMemory(Long sessionId) {
        try {
            //已压缩的部分由摘要承载，只回源摘要之后的消息
            ChatSession session = chatSessionMapper.selectById(sessionId);
            int cutoff = session == null || session.getSummarySeq() == null ? 0 : session.getSummarySeq();
            List<ChatMessage> recent = chatMessageMapper.selectRecentAfterSeq(sessionId, cutoff, 30);
            if (recent.isEmpty()) {
                return;
            }
            List<dev.langchain4j.data.message.ChatMessage> messages = new ArrayList<>();
            for (ChatMessage message : recent) {
                if ("assistant".equals(message.getRole())) {
                    messages.add(AiMessage.from(message.getContent()));
                } else {
                    messages.add(UserMessage.from(message.getContent()));
                }
            }
            ChatMemory memory = chatMemoryFactory.get(sessionId);
            memory.set(messages);
            chatMessageLog.resetSeq(sessionId, chatMessageMapper.selectMaxSeq(sessionId));
            log.info("对话记忆已从数据库重建，sessionId={}，messages={}", sessionId, messages.size());
        } catch (RuntimeException e) {
            log.warn("对话记忆重建失败，sessionId={}，reason={}", sessionId, e.getMessage());
        }
    }

    /**
     * 回写会话的消息条数与估算用量。
     *
     * @param sessionId 会话主键
     */
    private void refreshStats(Long sessionId) {
        Map<String, Object> summary = chatMessageMapper.summaryBySession(sessionId);
        if (summary == null) {
            return;
        }
        ChatSession session = chatSessionMapper.selectById(sessionId);
        if (session == null) {
            return;
        }
        session.setMessageCount(intOf(summary.get("messageCount")));
        session.setTokenUsed(intOf(summary.get("tokenUsed")));
        chatSessionMapper.updateById(session);
    }

    /**
     * 队列条目转实体。
     *
     * @param sessionId 会话主键
     * @param entry     队列条目
     * @return 实体
     */
    private ChatMessage toEntity(Long sessionId, ChatMessageLog.LogEntry entry) {
        ChatMessage message = new ChatMessage();
        message.setSessionId(sessionId);
        message.setSeq((int) entry.seq());
        message.setRole(entry.role());
        message.setContent(entry.content());
        message.setReferTaskIds(entry.referIds());
        message.setTokenUsed(entry.tokenUsed());
        return message;
    }

    /**
     * 空值转零。
     *
     * @param value 数值
     * @return 整数
     */
    private int intOf(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }
}
