package com.findebate.tool;

import java.util.List;

/**
 * 工具返回结构，模型引用的数值都带来源与单位。
 *
 * @param name   结果名称
 * @param source 数据来源，如 600519.annual.2024
 * @param period 数据期间
 * @param values 指标列表
 * @param note   说明，附注口径或不可用原因
 */
public record ToolResult(String name, String source, String period, List<ToolValue> values, String note) {
}
