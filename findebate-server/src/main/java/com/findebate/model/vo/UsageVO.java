package com.findebate.model.vo;

import java.util.List;

/**
 * 任务用量汇总。
 *
 * @param taskId       任务主键
 * @param callCount    调用次数
 * @param inputTokens  输入 Token
 * @param outputTokens 输出 Token
 * @param totalTokens  合计 Token
 * @param budget       任务预算上限
 * @param stages       分阶段汇总
 */
public record UsageVO(Long taskId, int callCount, int inputTokens, int outputTokens, int totalTokens,
                      int budget, List<StageUsageVO> stages) {
}
