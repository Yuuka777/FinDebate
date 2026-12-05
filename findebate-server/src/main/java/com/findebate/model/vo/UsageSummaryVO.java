package com.findebate.model.vo;

import java.util.List;

/**
 * 跨任务用量汇总。
 *
 * @param callCount    调用次数
 * @param inputTokens  输入 Token
 * @param outputTokens 输出 Token
 * @param totalTokens  合计 Token
 * @param taskCount    有调用的任务数
 * @param stages       分阶段汇总
 * @param daily        近 N 天每日用量
 * @param topTasks     消耗最高的任务
 */
public record UsageSummaryVO(int callCount, int inputTokens, int outputTokens, int totalTokens,
                             int taskCount, List<StageUsageVO> stages, List<DailyUsageVO> daily,
                             List<TopTaskUsageVO> topTasks) {
}
