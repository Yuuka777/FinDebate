package com.findebate.chat;

import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

/**
 * 按会话创建窗口记忆，消息由 Redis 承载。
 *
 * <p>窗口必须大于单会话允许的消息上限（10 条），否则滑窗会挤掉尚未落库的内容。</p>
 */
@Component
public class ChatMemoryFactory {

    /**
     * 记忆窗口，取会话上限的三倍，留足落库缓冲。
     */
    private static final int MAX_MESSAGES = 30;

    @Resource
    private RedisChatMemoryStore redisChatMemoryStore;

    /**
     * 获取指定会话的记忆。
     *
     * @param sessionId 会话主键
     * @return 窗口记忆
     */
    public ChatMemory get(Long sessionId) {
        return MessageWindowChatMemory.builder()
                .id(sessionId)
                .maxMessages(MAX_MESSAGES)
                .chatMemoryStore(redisChatMemoryStore)
                .alwaysKeepSystemMessageFirst(false)
                .build();
    }
}
