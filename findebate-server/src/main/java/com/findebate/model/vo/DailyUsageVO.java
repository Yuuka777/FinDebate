package com.findebate.model.vo;

/**
 * 单日用量。
 *
 * @param date        日期，yyyy-MM-dd
 * @param calls       调用次数
 * @param totalTokens 合计 Token
 */
public record DailyUsageVO(String date, int calls, int totalTokens) {
}
