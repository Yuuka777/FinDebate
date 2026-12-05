package com.findebate.knowledge;

import jakarta.annotation.Resource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Redis 原生向量索引测试，使用真实实例。
 */
@SpringBootTest
class KnowledgeStoreTest {

    /**
     * 向量维度，与配置一致。
     */
    private static final int DIMENSION = 1024;

    @Resource
    private KnowledgeStore knowledgeStore;
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    private String industry;
    private final List<Long> created = new ArrayList<>();

    /**
     * 使用独立行业名隔离测试数据。
     */
    @BeforeEach
    void setUp() {
        industry = "测试行业" + System.nanoTime();
    }

    /**
     * 清理写入的文档。
     */
    @AfterEach
    void tearDown() {
        created.forEach(taskId -> {
            stringRedisTemplate.delete("fd:kb:report:" + taskId);
            stringRedisTemplate.delete("fd:kb:error:" + taskId);
        });
    }

    /**
     * 验证同向向量优先召回，反向向量被距离阈值过滤。
     */
    @Test
    void shouldSearchByVectorDistance() {
        long now = Instant.now().getEpochSecond();
        save("同一方向", vector(1f, 0f), now);
        save("相近方向", vector(0.9f, 0.436f), now);
        save("相反方向", vector(-1f, 0f), now);

        List<KnowledgeEntry> hits = knowledgeStore.searchReports(industry, vector(1f, 0f), 0, 2, 0.2);

        assertFalse(hits.isEmpty());
        assertEquals("同一方向", hits.getFirst().companyName());
        assertTrue(hits.size() <= 2);
    }

    /**
     * 验证只召回指定行业的条目。
     */
    @Test
    void shouldFilterByIndustry() {
        save("本行业公司", vector(1f, 0f), Instant.now().getEpochSecond());
        long otherTaskId = System.nanoTime();
        created.add(otherTaskId);
        knowledgeStore.saveReport(new KnowledgeEntry("report", otherTaskId, "000001", "其他行业公司",
                industry + "其他", "通过", "摘要", BigDecimal.TEN, Instant.now().getEpochSecond(), null),
                vector(1f, 0f));

        List<KnowledgeEntry> hits = knowledgeStore.searchReports(industry, vector(1f, 0f), 0, 5, 1);

        assertEquals(1, hits.size());
        assertEquals("本行业公司", hits.getFirst().companyName());
    }

    /**
     * 验证错误样本按时间倒序返回。
     */
    @Test
    void shouldReturnRecentErrors() {
        long older = Instant.now().minusSeconds(60).getEpochSecond();
        long newer = Instant.now().getEpochSecond();
        saveError("较早错误", older);
        saveError("较新错误", newer);

        List<KnowledgeEntry> errors = knowledgeStore.recentErrors(industry, 2);

        assertEquals(2, errors.size());
        assertEquals("较新错误", errors.getFirst().summary());
    }

    /**
     * 写入一条报告。
     *
     * @param name   公司名
     * @param vector 向量
     * @param at     时间戳
     */
    private void save(String name, float[] vector, long at) {
        long taskId = System.nanoTime();
        created.add(taskId);
        knowledgeStore.saveReport(new KnowledgeEntry("report", taskId, "600519", name, industry,
                "通过", "历史摘要", new BigDecimal("100"), at, null), vector);
    }

    /**
     * 写入一条错误样本。
     *
     * @param summary 摘要
     * @param at      时间戳
     */
    private void saveError(String summary, long at) {
        long taskId = System.nanoTime();
        created.add(taskId);
        knowledgeStore.saveError(new KnowledgeEntry("error", taskId, "600519", "贵州茅台", industry,
                null, summary, BigDecimal.ONE, at, null));
    }

    /**
     * 构造 1024 维向量，仅前两维有值。
     *
     * @param first  第一维
     * @param second 第二维
     * @return 向量
     */
    private float[] vector(float first, float second) {
        float[] vector = new float[DIMENSION];
        vector[0] = first;
        vector[1] = second;
        return vector;
    }
}
