package com.findebate.model.vo;

/**
 * 单个阶段的用量汇总。
 *
 * @param stage       阶段代码
 * @param name        阶段中文名
 * @param calls       调用次数
 * @param inputTokens 输入 Token
 * @param outputTokens 输出 Token
 * @param totalTokens 合计 Token
 */
public record StageUsageVO(String stage, String name, int calls, int inputTokens, int outputTokens, int totalTokens) {
}
