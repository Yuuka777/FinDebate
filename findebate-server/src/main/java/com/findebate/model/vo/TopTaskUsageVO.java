package com.findebate.model.vo;

/**
 * 消耗最高的任务。
 *
 * @param taskId      任务主键
 * @param taskName    任务名
 * @param companyName 公司名
 * @param calls       调用次数
 * @param totalTokens 合计 Token
 */
public record TopTaskUsageVO(Long taskId, String taskName, String companyName, int calls, int totalTokens) {
}
