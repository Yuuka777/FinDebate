package com.findebate.knowledge;

import com.findebate.datasource.CompanyData;
import com.findebate.datasource.CompanyQuote;
import com.findebate.llm.EmbeddingService;
import com.findebate.properties.VectorProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 知识召回过滤逻辑测试，存储与向量模型用替身。
 */
class KnowledgeServiceTest {

    private KnowledgeService service;
    private KnowledgeStore store;
    private EmbeddingService embeddingService;

    /**
     * 构造固定向量的环境。
     */
    @BeforeEach
    void setUp() {
        VectorProperties properties = new VectorProperties();
        properties.setEnabled(true);
        properties.setMaxRecall(2);
        properties.setMaxAgeDays(365);
        properties.setMaxPriceDeviation(0.3);
        properties.setSimilarityThreshold(0.35);

        store = mock(KnowledgeStore.class);
        embeddingService = mock(EmbeddingService.class);
        when(embeddingService.enabled()).thenReturn(true);
        when(embeddingService.embed(anyString())).thenReturn(new float[]{1f, 0f});

        service = new KnowledgeService();
        ReflectionTestUtils.setField(service, "knowledgeStore", store);
        ReflectionTestUtils.setField(service, "embeddingService", embeddingService);
        ReflectionTestUtils.setField(service, "vectorProperties", properties);
    }

    /**
     * 验证同行业其他公司的条目会被召回，跨公司不比较股价。
     */
    @Test
    void shouldRecallCrossCompanyEntries() {
        when(store.findByIndustry(eq("report"), eq("酿酒行业"))).thenReturn(List.of(
                entry("600519", "贵州茅台", new BigDecimal("1500"), Instant.now().getEpochSecond(), 0.9f),
                entry("000568", "泸州老窖", new BigDecimal("200"), Instant.now().getEpochSecond(), 0.8f)));

        List<String> references = service.recallReferences("酿酒行业", "000858", null,
                new BigDecimal("1480"), "五粮液 酿酒行业");

        assertEquals(2, references.size());
        assertTrue(references.getFirst().contains("贵州茅台"));
    }

    /**
     * 验证同一公司股价大幅变动时，旧结论不再参考。
     */
    @Test
    void shouldSkipSameCompanyWhenPriceMoved() {
        when(store.findByIndustry(eq("report"), eq("酿酒行业"))).thenReturn(List.of(
                entry("600519", "贵州茅台", new BigDecimal("1500"), Instant.now().getEpochSecond(), 0.9f)));

        List<String> references = service.recallReferences("酿酒行业", "600519", null,
                new BigDecimal("500"), "贵州茅台 酿酒行业");

        assertTrue(references.isEmpty());
    }

    /**
     * 验证过期条目不被召回。
     */
    @Test
    void shouldSkipStaleEntry() {
        long old = Instant.now().minusSeconds(400L * 24 * 3600).getEpochSecond();
        when(store.findByIndustry(eq("report"), eq("酿酒行业"))).thenReturn(List.of(
                entry("600519", "贵州茅台", new BigDecimal("1500"), old, 0.9f)));

        assertTrue(service.recallReferences("酿酒行业", "000858", null, new BigDecimal("1480"), "query").isEmpty());
    }

    /**
     * 验证相似度低于阈值时丢弃。
     */
    @Test
    void shouldDropLowSimilarity() {
        when(store.findByIndustry(eq("report"), eq("酿酒行业"))).thenReturn(List.of(
                entry("600519", "贵州茅台", new BigDecimal("1500"), Instant.now().getEpochSecond(), 0.1f)));

        assertTrue(service.recallReferences("酿酒行业", "000858", null, new BigDecimal("1480"), "query").isEmpty());
    }

    /**
     * 验证错误样本按时间倒序返回。
     */
    @Test
    void shouldRecallErrorHints() {
        when(store.findByIndustry(eq("error"), eq("酿酒行业"))).thenReturn(List.of(
                new KnowledgeEntry("error", 1L, "600519", "贵州茅台", "酿酒行业", null,
                        "报告出现无来源数字 77.77", null, Instant.now().getEpochSecond(), null)));

        List<String> hints = service.recallErrorHints("酿酒行业");
        assertEquals(1, hints.size());
        assertTrue(hints.getFirst().contains("77.77"));
    }

    /**
     * 构造知识条目。
     *
     * @param code     公司代码
     * @param name     公司名
     * @param price    股价
     * @param created  创建时间
     * @param firstDim 向量首维，用于控制相似度
     * @return 条目
     */
    private KnowledgeEntry entry(String code, String name, BigDecimal price, long created, float firstDim) {
        float[] vector = {firstDim, (float) Math.sqrt(Math.max(0, 1 - firstDim * firstDim))};
        return new KnowledgeEntry("report", 1L, code, name, "酿酒行业", "待定",
                "护城河强但估值偏高", price, created, VectorMath.toBase64(vector));
    }
}
