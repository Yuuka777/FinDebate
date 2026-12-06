package com.findebate.chat;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ChatMessageDeserializer;
import dev.langchain4j.data.message.ChatMessageSerializer;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * 基于 Redis 的对话记忆存储，每个会话一个 key。
 *
 * <p>写入时把会话标记为脏，由定时任务异步落库。</p>
 */
@Slf4j
@Component
public class RedisChatMemoryStore implements ChatMemoryStore {

    /**
     * 会话记忆 key 前缀。
     */
    private static final String KEY_PREFIX = "chat:memory:";

    /**
     * 待落库会话集合。
     */
    private static final String DIRTY_KEY = "chat:dirty";

    /**
     * 记忆有效期，每次写入续期。
     */
    private static final Duration TTL = Duration.ofDays(7);

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 读取会话记忆。
     *
     * @param memoryId 会话主键
     * @return 消息列表，不存在时返回空列表
     */
    @Override
    public List<ChatMessage> getMessages(Object memoryId) {
        String json = stringRedisTemplate.opsForValue().get(key(memoryId));
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return ChatMessageDeserializer.messagesFromJson(json);
        } catch (RuntimeException e) {
            log.warn("会话记忆解析失败，memoryId={}，reason={}", memoryId, e.getMessage());
            return List.of();
        }
    }

    /**
     * 覆盖写入会话记忆，并标记为待落库。
     *
     * @param memoryId 会话主键
     * @param messages 消息列表
     */
    @Override
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
        String key = key(memoryId);
        stringRedisTemplate.opsForValue().set(key, ChatMessageSerializer.messagesToJson(messages), TTL);
        stringRedisTemplate.opsForSet().add(DIRTY_KEY, String.valueOf(memoryId));
    }

    /**
     * 删除会话记忆。
     *
     * @param memoryId 会话主键
     */
    @Override
    public void deleteMessages(Object memoryId) {
        stringRedisTemplate.delete(key(memoryId));
        stringRedisTemplate.opsForSet().remove(DIRTY_KEY, String.valueOf(memoryId));
    }

    /**
     * 取出所有待落库的会话。
     *
     * @return 会话主键集合
     */
    public List<String> dirtySessions() {
        var members = stringRedisTemplate.opsForSet().members(DIRTY_KEY);
        return members == null ? List.of() : List.copyOf(members);
    }

    /**
     * 清理单个会话的脏标记。
     *
     * @param sessionId 会话主键
     */
    public void clearDirty(String sessionId) {
        stringRedisTemplate.opsForSet().remove(DIRTY_KEY, sessionId);
    }

    /**
     * 判断记忆是否已过期或被淘汰。
     *
     * @param sessionId 会话主键
     * @return 存在时为 true
     */
    public boolean exists(Long sessionId) {
        return Boolean.TRUE.equals(stringRedisTemplate.hasKey(key(sessionId)));
    }

    /**
     * 会话记忆 key。
     *
     * @param memoryId 会话主键
     * @return Redis key
     */
    private String key(Object memoryId) {
        return KEY_PREFIX + memoryId;
    }
}
