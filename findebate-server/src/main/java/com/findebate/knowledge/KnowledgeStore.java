package com.findebate.knowledge;

import com.findebate.common.json.JsonCodec;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 知识库存储：条目存 Redis 字符串，行业索引用 Set 维护。
 *
 * <p>数据量在千条以内，检索时取同行业全部条目在应用内算余弦，
 * 不依赖 Redis 的向量索引模块。</p>
 */
@Slf4j
@Component
public class KnowledgeStore {

    /**
     * key 前缀。
     */
    private static final String PREFIX = "fd:knowledge:";

    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private JsonCodec jsonCodec;

    /**
     * 写入一条知识。
     *
     * @param entry 知识条目
     */
    public void save(KnowledgeEntry entry) {
        stringRedisTemplate.opsForValue().set(entryKey(entry.type(), entry.taskId()), jsonCodec.toJson(entry));
        stringRedisTemplate.opsForSet().add(industryKey(entry.type(), entry.industry()), String.valueOf(entry.taskId()));
    }

    /**
     * 读取某行业的全部知识。
     *
     * @param type     类型
     * @param industry 行业
     * @return 知识列表，读取失败的条目跳过
     */
    public List<KnowledgeEntry> findByIndustry(String type, String industry) {
        Set<String> ids = stringRedisTemplate.opsForSet().members(industryKey(type, industry));
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<String> keys = ids.stream().map(id -> entryKey(type, id)).toList();
        List<String> values = stringRedisTemplate.opsForValue().multiGet(keys);
        List<KnowledgeEntry> entries = new ArrayList<>();
        if (values == null) {
            return entries;
        }
        for (String value : values) {
            if (value == null) {
                continue;
            }
            try {
                entries.add(jsonCodec.parse(value, KnowledgeEntry.class));
            } catch (RuntimeException e) {
                log.warn("知识条目解析失败，reason={}", e.getMessage());
            }
        }
        return entries;
    }

    /**
     * 统计某行业的条目数，用于日志与排查。
     *
     * @param type     类型
     * @param industry 行业
     * @return 条目数
     */
    public long count(String type, String industry) {
        Long size = stringRedisTemplate.opsForSet().size(industryKey(type, industry));
        return size == null ? 0 : size;
    }

    /**
     * 条目 key。
     *
     * @param type   类型
     * @param taskId 任务主键
     * @return Redis key
     */
    private String entryKey(String type, Object taskId) {
        return PREFIX + type + ":" + taskId;
    }

    /**
     * 行业索引 key。
     *
     * @param type     类型
     * @param industry 行业
     * @return Redis key
     */
    private String industryKey(String type, String industry) {
        return PREFIX + "industry:" + type + ":" + industry;
    }
}
