package com.findebate.model.sse;

/**
 * 报告正文增量事件。
 *
 * @param taskId 任务主键
 * @param text   增量文本
 */
public record DeltaEvent(Long taskId, String text) {
}
