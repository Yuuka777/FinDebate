package com.findebate.model.sse;

/**
 * 任务结束事件。
 *
 * @param taskId    任务主键
 * @param status    任务状态
 * @param statusName 状态中文名
 * @param tokenUsed 累计消耗 Token
 * @param elapsedMs 总耗时
 */
public record DoneEvent(Long taskId, String status, String statusName, int tokenUsed, long elapsedMs) {
}
