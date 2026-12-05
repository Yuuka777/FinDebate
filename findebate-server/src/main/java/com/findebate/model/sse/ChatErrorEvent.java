package com.findebate.model.sse;

/**
 * 对话失败。
 *
 * @param code    错误码
 * @param message 错误说明
 */
public record ChatErrorEvent(String code, String message) {
}
