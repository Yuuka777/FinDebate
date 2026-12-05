package com.findebate.model.vo;

/**
 * 对话可选的报告。
 *
 * @param taskId        任务主键
 * @param taskName      任务名
 * @param companyName   公司名
 * @param companyCode   公司代码
 * @param conclusion    结论代码
 * @param conclusionName 结论中文名
 * @param finishTime    完成时间
 */
public record ChatReportVO(Long taskId, String taskName, String companyName, String companyCode,
                           String conclusion, String conclusionName, String finishTime) {
}
