package com.findebate.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 金额与比率计算工具，统一精度与舍入方式。
 */
public final class BigDecimalMath {

    /**
     * 中间计算保留位数。
     */
    public static final int CALC_SCALE = 10;

    /**
     * 对外输出保留位数。
     */
    public static final int OUTPUT_SCALE = 2;

    /**
     * 牛顿迭代上限次数。
     */
    private static final int NEWTON_MAX_TIMES = 60;

    /**
     * 牛顿迭代收敛阈值。
     */
    private static final BigDecimal NEWTON_EPSILON = new BigDecimal("1E-12");

    /**
     * 百分比基数。
     */
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    /**
     * 私有构造方法，工具类只提供静态方法。
     */
    private BigDecimalMath() {
    }

    /**
     * 求 n 次方根，用于计算复合增长率。
     *
     * @param value 被开方数，需为非负数
     * @param n     开方次数
     * @return n 次方根，保留中间计算精度
     * @throws IllegalArgumentException 被开方数为负或开方次数小于 1 时抛出
     */
    public static BigDecimal nthRoot(BigDecimal value, int n) {
        if (value.signum() < 0) {
            throw new IllegalArgumentException("被开方数不能为负数");
        }
        if (n < 1) {
            throw new IllegalArgumentException("开方次数必须大于 0");
        }
        if (value.signum() == 0) {
            return BigDecimal.ZERO;
        }
        //以 1 作为初始值做牛顿迭代
        BigDecimal current = BigDecimal.ONE;
        for (int i = 0; i < NEWTON_MAX_TIMES; i++) {
            BigDecimal power = current.pow(n - 1);
            BigDecimal divisor = BigDecimal.valueOf(n).multiply(power);
            BigDecimal delta = current.pow(n).subtract(value)
                    .divide(divisor, CALC_SCALE + 5, RoundingMode.HALF_UP);
            BigDecimal next = current.subtract(delta);
            //变化量小于阈值即认为收敛
            if (next.subtract(current).abs().compareTo(NEWTON_EPSILON) <= 0) {
                return next.setScale(CALC_SCALE, RoundingMode.HALF_UP);
            }
            current = next;
        }
        return current.setScale(CALC_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * 做除法并保留中间计算精度。
     *
     * @param dividend 被除数
     * @param divisor  除数
     * @return 商
     * @throws ArithmeticException 除数为 0 时抛出
     */
    public static BigDecimal divide(BigDecimal dividend, BigDecimal divisor) {
        return dividend.divide(divisor, CALC_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * 按输出精度四舍五入。
     *
     * @param value 数值
     * @return 保留两位小数的数值
     */
    public static BigDecimal scale2(BigDecimal value) {
        return value.setScale(OUTPUT_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * 计算百分比数值，如 0.1963 得到 19.63。
     *
     * @param numerator   分子
     * @param denominator 分母
     * @return 百分数，保留两位小数
     */
    public static BigDecimal percent(BigDecimal numerator, BigDecimal denominator) {
        return scale2(divide(numerator, denominator).multiply(HUNDRED));
    }

    /**
     * 判断数值是否大于 0。
     *
     * @param value 数值
     * @return 正数时为 true
     */
    public static boolean isPositive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }
}
