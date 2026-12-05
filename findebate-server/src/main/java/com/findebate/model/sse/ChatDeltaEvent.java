package com.findebate.model.sse;

/**
 * 对话正文增量。
 *
 * @param text 增量文本
 */
public record ChatDeltaEvent(String text) {
}
