package com.findebate.model.sse;

/**
 * 事件信封，统一携带序号与时间戳。
 *
 * @param seq  任务内自增序号
 * @param ts   毫秒时间戳
 * @param data 事件负载
 */
public record EventEnvelope(long seq, long ts, Object data) {
}
