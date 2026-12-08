package com.findebate.model.vo;

/**
 * 对话会话。
 *
 * @param id           会话主键
 * @param title        标题
 * @param tokenUsed    已用 Token
 * @param messageCount 消息条数
 * @param maxTokens    Token 上限
 * @param maxMessages  消息条数上限
 * @param compressed   是否已生成历史摘要
 */
public record ChatSessionVO(Long id, String title, int tokenUsed, int messageCount, int maxTokens,
                            int maxMessages, boolean compressed) {
}
