package com.findebate.chat;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Redis 对话记忆读写测试。
 */
@SpringBootTest
class ChatMemoryStoreTest {

    @Resource
    private RedisChatMemoryStore store;
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    private Long sessionId;

    /**
     * 使用独立会话号隔离测试数据。
     */
    @BeforeEach
    void setUp() {
        sessionId = System.nanoTime();
    }

    /**
     * 清理记忆与脏标记。
     */
    @AfterEach
    void tearDown() {
        store.deleteMessages(sessionId);
        stringRedisTemplate.delete("chat:log:" + sessionId);
        stringRedisTemplate.delete("chat:seq:" + sessionId);
    }

    /**
     * 验证写入后可原样读回，并带 TTL 与脏标记。
     */
    @Test
    void shouldStoreAndReadMessages() {
        List<ChatMessage> messages = List.of(UserMessage.from("你好"), AiMessage.from("在的"));
        store.updateMessages(sessionId, messages);

        List<ChatMessage> loaded = store.getMessages(sessionId);
        assertEquals(2, loaded.size());
        assertEquals("你好", ((UserMessage) loaded.get(0)).singleText());
        assertEquals("在的", ((AiMessage) loaded.get(1)).text());

        Long ttl = stringRedisTemplate.getExpire("chat:memory:" + sessionId);
        assertNotNull(ttl);
        assertTrue(ttl > 0, "记忆应带过期时间");
        assertTrue(store.dirtySessions().contains(String.valueOf(sessionId)));
    }

    /**
     * 验证删除后为空，脏标记同步清除。
     */
    @Test
    void shouldDeleteMessages() {
        store.updateMessages(sessionId, List.of(UserMessage.from("临时")));
        store.deleteMessages(sessionId);

        assertTrue(store.getMessages(sessionId).isEmpty());
        assertFalse(store.exists(sessionId));
        assertFalse(store.dirtySessions().contains(String.valueOf(sessionId)));
    }
}
