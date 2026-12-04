package com.findebate.tool;

import java.math.BigDecimal;

/**
 * 单个指标值。
 *
 * @param label 指标名称
 * @param value 指标数值
 * @param unit  单位，如 %、倍、亿元
 */
public record ToolValue(String label, BigDecimal value, String unit) {
}
