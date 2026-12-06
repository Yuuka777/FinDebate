package com.findebate.chat;

import com.findebate.mapper.ChatSessionMapper;
import com.findebate.model.entity.ChatSession;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/**
 * 会话标题生成：首条提问时由模型调用工具写入，失败时用问题前 20 字兜底。
 */
@Slf4j
@Component
public class ChatTitleService {

    /**
     * 默认标题。
     */
    private static final String DEFAULT_TITLE = "新对话";

    /**
     * 兜底标题长度。
     */
    private static final int FALLBACK_LENGTH = 20;

    @Resource
    private TaskChatModelFactoryHolder modelHolder;
    @Resource
    private ChatSessionMapper chatSessionMapper;

    /**
     * 为首轮提问生成标题。
     *
     * @param sessionId 会话主键
     * @param question  用户问题
     */
    public void generate(Long sessionId, String question) {
        try {
            ChatTitleAgent agent = AiServices.builder(ChatTitleAgent.class)
                    .chatModel(modelHolder.titleModel())
                    .tools(new ChatTitleTool(sessionId, chatSessionMapper))
                    .build();
            agent.generate(question);
        } catch (RuntimeException e) {
            log.warn("会话标题生成失败，sessionId={}，reason={}", sessionId, e.getMessage());
        }
        fallback(sessionId, question);
    }

    /**
     * 标题仍为默认值时用问题兜底。
     *
     * @param sessionId 会话主键
     * @param question  用户问题
     */
    private void fallback(Long sessionId, String question) {
        ChatSession session = chatSessionMapper.selectById(sessionId);
        if (session == null || !DEFAULT_TITLE.equals(session.getTitle())) {
            return;
        }
        String title = StringUtils.abbreviate(StringUtils.trimToEmpty(question), FALLBACK_LENGTH);
        if (title.isBlank()) {
            return;
        }
        session.setTitle(title);
        chatSessionMapper.updateById(session);
        log.info("会话标题使用兜底值，sessionId={}，title={}", sessionId, title);
    }
}
