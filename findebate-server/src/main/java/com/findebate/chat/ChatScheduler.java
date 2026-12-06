package com.findebate.chat;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 定时把 Redis 中的待落库对话批量写入 MySQL。
 */
@Slf4j
@Component
public class ChatScheduler {

    @Resource
    private RedisChatMemoryStore redisChatMemoryStore;
    @Resource
    private ChatPersistenceService chatPersistenceService;

    /**
     * 扫描待落库会话并逐个写入。
     */
    @Scheduled(fixedDelayString = "${findebate.chat.flush-interval-ms:10000}")
    public void flush() {
        List<String> sessions = redisChatMemoryStore.dirtySessions();
        for (String sessionId : sessions) {
            try {
                chatPersistenceService.persist(Long.valueOf(sessionId));
            } catch (RuntimeException e) {
                log.warn("定时落库失败，sessionId={}，reason={}", sessionId, e.getMessage());
            }
        }
    }
}
