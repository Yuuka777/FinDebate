package com.findebate.knowledge;

import java.math.BigDecimal;

/**
 * 知识条目：报告摘要或错误样本。
 *
 * @param type        类型，report 或 error
 * @param taskId      来源任务主键
 * @param companyCode 公司代码
 * @param companyName 公司名称
 * @param industry    行业名
 * @param conclusion  结论，错误样本为空
 * @param summary     摘要文本
 * @param price       生成时的股价，用于判断前提是否变化
 * @param createdAt   写入时间戳（秒）
 * @param vector      向量，Base64 编码的 float 数组
 */
public record KnowledgeEntry(String type, Long taskId, String companyCode, String companyName,
                             String industry, String conclusion, String summary, BigDecimal price,
                             long createdAt, String vector) {
}
