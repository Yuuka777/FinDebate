package com.findebate.common.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 金额计算工具测试。
 */
class BigDecimalMathTest {

    /**
     * 误差阈值。
     */
    private static final BigDecimal TOLERANCE = new BigDecimal("1E-9");

    /**
     * 验证平方根与立方根计算。
     */
    @Test
    void shouldComputeNthRoot() {
        assertTrue(BigDecimalMath.nthRoot(new BigDecimal("1.44"), 2)
                .subtract(new BigDecimal("1.2")).abs().compareTo(TOLERANCE) < 0);
        assertTrue(BigDecimalMath.nthRoot(new BigDecimal("1.331"), 3)
                .subtract(new BigDecimal("1.1")).abs().compareTo(TOLERANCE) < 0);
    }

    /**
     * 验证零与负数开方的边界。
     */
    @Test
    void shouldHandleZeroAndNegative() {
        assertEquals(0, BigDecimalMath.nthRoot(BigDecimal.ZERO, 2).compareTo(BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> BigDecimalMath.nthRoot(new BigDecimal("-1"), 2));
        assertThrows(IllegalArgumentException.class,
                () -> BigDecimalMath.nthRoot(new BigDecimal("1"), 0));
    }

    /**
     * 验证除法、百分比与输出精度。
     */
    @Test
    void shouldComputeRatioAndPercent() {
        assertEquals(0, BigDecimalMath.divide(new BigDecimal("10"), new BigDecimal("4"))
                .compareTo(new BigDecimal("2.5")));
        assertEquals(0, BigDecimalMath.percent(new BigDecimal("569.33"), new BigDecimal("2900.39"))
                .compareTo(new BigDecimal("19.63")));
        assertEquals(new BigDecimal("1.01"), BigDecimalMath.scale2(new BigDecimal("1.005")));
        assertTrue(BigDecimalMath.isPositive(new BigDecimal("0.01")));
    }
}
