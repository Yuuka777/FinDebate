package com.findebate.model.vo;

/**
 * 对话消息。
 *
 * @param id           消息主键
 * @param role         user / assistant
 * @param content      正文
 * @param referTaskIds 引用的报告任务 id，逗号分隔
 * @param tokenUsed    本条用量
 */
public record ChatMessageVO(Long id, String role, String content, String referTaskIds, int tokenUsed) {
}
