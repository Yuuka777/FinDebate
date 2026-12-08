package com.findebate.model.sse;

/**
 * 对话本条结束。
 *
 * @param messageId       助手消息主键
 * @param tokenUsed       本条用量
 * @param sessionTokens   会话累计用量
 * @param sessionMessages 会话累计消息数
 * @param compressed      本轮是否触发了历史压缩
 */
public record ChatDoneEvent(Long messageId, int tokenUsed, int sessionTokens, int sessionMessages,
                            boolean compressed) {
}
