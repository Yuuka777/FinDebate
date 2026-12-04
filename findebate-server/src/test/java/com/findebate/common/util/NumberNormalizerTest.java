package com.findebate.common.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 数字提取测试。
 */
class NumberNormalizerTest {

    private final NumberNormalizer normalizer = new NumberNormalizer();

    /**
     * 验证百分号、千分位与负数都能提取。
     */
    @Test
    void shouldExtractNumbers() {
        var tokens = normalizer.extract("营收 1,708.99 亿元，增速 -3.5%，毛利率 91.93%");
        assertEquals(3, tokens.size());
        assertEquals(0, new BigDecimal("1708.99").compareTo(tokens.get(0).value()));
        assertEquals(0, new BigDecimal("-3.5").compareTo(tokens.get(1).value()));
    }

    /**
     * 验证空文本返回空列表。
     */
    @Test
    void shouldReturnEmptyForBlank() {
        assertEquals(0, normalizer.extract("").size());
        assertEquals(0, normalizer.extract(null).size());
    }
}
