package com.findebate.chat;

import com.findebate.mapper.ChatSessionMapper;
import com.findebate.model.entity.ChatSession;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;

/**
 * 会话标题工具：由模型调用，工具负责校验字数并写库。
 *
 * <p>每个会话新建一个实例，避免多会话并发时互相覆盖。</p>
 */
@Slf4j
public class ChatTitleTool {

    /**
     * 标题最大字符数。
     */
    private static final int MAX_LENGTH = 20;

    /**
     * 会话主键。
     */
    private final Long sessionId;

    /**
     * 会话持久层。
     */
    private final ChatSessionMapper chatSessionMapper;

    /**
     * 构造工具。
     *
     * @param sessionId         会话主键
     * @param chatSessionMapper 会话持久层
     */
    public ChatTitleTool(Long sessionId, ChatSessionMapper chatSessionMapper) {
        this.sessionId = sessionId;
        this.chatSessionMapper = chatSessionMapper;
    }

    /**
     * 设置会话标题，由模型调用。
     *
     * @param title 标题
     * @return 设置结果，字数不合规时返回错误说明让模型重试
     */
    @Tool("设置当前会话的标题，用于在会话列表中展示")
    public String setTitle(@P("标题，不超过 20 个字，不加引号、不加标点结尾") String title) {
        String cleaned = clean(title);
        if (cleaned.isEmpty()) {
            return "标题为空，请重新生成一个不超过 20 字的标题";
        }
        if (cleaned.length() > MAX_LENGTH) {
            return "标题长度 " + cleaned.length() + " 超过 20 字，请压缩到 20 字以内再调用";
        }
        ChatSession session = chatSessionMapper.selectById(sessionId);
        if (session == null) {
            return "会话不存在";
        }
        session.setTitle(cleaned);
        chatSessionMapper.updateById(session);
        log.info("会话标题已生成，sessionId={}，title={}", sessionId, cleaned);
        return "标题设置成功";
    }

    /**
     * 去掉引号、空白与结尾标点。
     *
     * @param title 原始标题
     * @return 清洗后的标题
     */
    private String clean(String title) {
        if (title == null) {
            return "";
        }
        String value = title.replaceAll("[\"“”'‘’《》「」【】]", "").trim();
        return value.replaceAll("[。！？；，、.!?;,%s]+$", "");
    }
}
