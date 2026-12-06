package com.findebate.chat;

import com.findebate.mapper.ChatMessageMapper;
import com.findebate.mapper.ChatSessionMapper;
import com.findebate.model.entity.ChatSession;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 对话批量落库测试。
 */
@SpringBootTest
class ChatPersistenceTest {

    @Resource
    private ChatPersistenceService persistenceService;
    @Resource
    private ChatMessageLog chatMessageLog;
    @Resource
    private ChatMessageMapper chatMessageMapper;
    @Resource
    private ChatSessionMapper chatSessionMapper;
    @Resource
    private RedisChatMemoryStore redisChatMemoryStore;
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    private Long sessionId;

    /**
     * 建一个测试会话。
     */
    @BeforeEach
    void setUp() {
        ChatSession session = new ChatSession();
        session.setTitle("落库测试");
        session.setTokenUsed(0);
        session.setMessageCount(0);
        chatSessionMapper.insert(session);
        sessionId = session.getId();
        chatMessageLog.resetSeq(sessionId, 0);
    }

    /**
     * 清理会话、消息与 Redis 残留。
     */
    @AfterEach
    void tearDown() {
        chatMessageMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.findebate.model.entity.ChatMessage>()
                .eq(com.findebate.model.entity.ChatMessage::getSessionId, sessionId));
        chatSessionMapper.deleteById(sessionId);
        chatMessageLog.clear(sessionId);
        redisChatMemoryStore.deleteMessages(sessionId);
        stringRedisTemplate.delete("chat:memory:" + sessionId);
    }

    /**
     * 验证入队消息按序号落库，重复落库不产生重复行。
     */
    @Test
    void shouldPersistInOrderAndBeIdempotent() {
        chatMessageLog.append(sessionId, "user", "第一问", "12,15", 0);
        chatMessageLog.append(sessionId, "assistant", "第一答", "", 120);

        persistenceService.persist(sessionId);
        persistenceService.persist(sessionId);

        var rows = chatMessageMapper.selectRecent(sessionId, 10);
        assertEquals(2, rows.size());
        assertEquals(1, rows.get(0).getSeq());
        assertEquals("user", rows.get(0).getRole());
        assertEquals("12,15", rows.get(0).getReferTaskIds());
        assertEquals(2, rows.get(1).getSeq());

        ChatSession session = chatSessionMapper.selectById(sessionId);
        assertEquals(2, session.getMessageCount());
        assertEquals(120, session.getTokenUsed());
    }
}
