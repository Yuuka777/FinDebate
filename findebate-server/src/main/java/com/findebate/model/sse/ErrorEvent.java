package com.findebate.model.sse;

/**
 * 任务失败事件。
 *
 * @param taskId  任务主键
 * @param code    错误码
 * @param message 错误说明
 */
public record ErrorEvent(Long taskId, String code, String message) {
}
