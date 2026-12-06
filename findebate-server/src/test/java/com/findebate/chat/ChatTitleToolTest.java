package com.findebate.chat;

import com.findebate.mapper.ChatSessionMapper;
import com.findebate.model.entity.ChatSession;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 会话标题工具测试：字数校验与写库。
 */
@SpringBootTest
@Transactional
class ChatTitleToolTest {

    @Resource
    private ChatSessionMapper chatSessionMapper;

    private Long sessionId;
    private ChatTitleTool tool;

    /**
     * 建一个默认标题的会话。
     */
    @BeforeEach
    void setUp() {
        ChatSession session = new ChatSession();
        session.setTitle("新对话");
        session.setTokenUsed(0);
        session.setMessageCount(0);
        chatSessionMapper.insert(session);
        sessionId = session.getId();
        tool = new ChatTitleTool(sessionId, chatSessionMapper);
    }

    /**
     * 验证合规标题写入成功。
     */
    @Test
    void shouldSetTitle() {
        String result = tool.setTitle("「茅台估值解读」");

        assertEquals("标题设置成功", result);
        assertEquals("茅台估值解读", chatSessionMapper.selectById(sessionId).getTitle());
    }

    /**
     * 验证超长标题被拒绝且不写库。
     */
    @Test
    void shouldRejectTooLongTitle() {
        String result = tool.setTitle("这是一个非常非常非常非常非常非常长的标题超过二十个字了");

        assertTrue(result.contains("超过 20 字"));
        assertEquals("新对话", chatSessionMapper.selectById(sessionId).getTitle());
    }

    /**
     * 验证空标题被拒绝。
     */
    @Test
    void shouldRejectBlankTitle() {
        String result = tool.setTitle("   ");

        assertTrue(result.contains("标题为空"));
        assertEquals("新对话", chatSessionMapper.selectById(sessionId).getTitle());
    }
}
