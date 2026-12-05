package com.findebate.chat;

import com.findebate.common.enums.TaskStatus;
import com.findebate.common.exception.BizException;
import com.findebate.mapper.AnalysisTaskMapper;
import com.findebate.mapper.ChatSessionMapper;
import com.findebate.model.dto.ChatRequest;
import com.findebate.model.entity.AnalysisTask;
import com.findebate.model.entity.ChatSession;
import com.findebate.model.vo.ChatReportVO;
import com.findebate.service.ChatService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 对话业务校验测试，不触发真实模型调用。
 */
@SpringBootTest
@Transactional
class ChatServiceTest {

    @Resource
    private ChatService chatService;
    @Resource
    private AnalysisTaskMapper analysisTaskMapper;
    @Resource
    private ChatSessionMapper chatSessionMapper;

    /**
     * 验证报告候选只包含已完成且有报告的任务。
     */
    @Test
    void shouldListOnlyCompletedReports() {
        AnalysisTask completed = task("对话候选A", TaskStatus.COMPLETED, "{\"conclusion\":\"GRAY\"}");
        AnalysisTask running = task("对话候选B", TaskStatus.CREATED, null);
        analysisTaskMapper.insert(completed);
        analysisTaskMapper.insert(running);

        List<ChatReportVO> reports = chatService.listReports("对话候选");

        assertEquals(1, reports.size());
        assertEquals("对话候选A", reports.getFirst().taskName());
    }

    /**
     * 验证超过 5 份报告被拒绝。
     */
    @Test
    void shouldRejectTooManyReports() {
        ChatSession session = session(0);
        ChatRequest request = new ChatRequest();
        request.setSessionId(session.getId());
        request.setContent("对比一下");
        request.setTaskIds(List.of(1L, 2L, 3L, 4L, 5L, 6L));

        BizException error = assertThrows(BizException.class,
                () -> chatService.send(session.getId(), request));
        assertTrue(error.getMessage().contains("最多选择"));
    }

    /**
     * 验证会话额度用完时拒绝。
     */
    @Test
    void shouldRejectWhenSessionExhausted() {
        ChatSession session = session(15000);
        ChatRequest request = new ChatRequest();
        request.setSessionId(session.getId());
        request.setContent("再问一次");
        request.setTaskIds(List.of(1L));

        BizException error = assertThrows(BizException.class,
                () -> chatService.send(session.getId(), request));
        assertTrue(error.getMessage().contains("额度已用完"));
    }

    /**
     * 验证未选报告被拒绝。
     */
    @Test
    void shouldRejectWithoutReports() {
        ChatSession session = session(0);
        ChatRequest request = new ChatRequest();
        request.setSessionId(session.getId());
        request.setContent("这报告什么意思");

        assertThrows(BizException.class, () -> chatService.send(session.getId(), request));
    }

    /**
     * 构造任务。
     *
     * @param name       任务名
     * @param status     状态
     * @param reportJson 报告 JSON
     * @return 任务
     */
    private AnalysisTask task(String name, TaskStatus status, String reportJson) {
        AnalysisTask task = new AnalysisTask();
        task.setCompanyCode("600519");
        task.setCompanyName("贵州茅台");
        task.setTaskName(name);
        task.setStatus(status);
        task.setTokenUsed(0);
        task.setDegraded(false);
        task.setReportJson(reportJson);
        return task;
    }

    /**
     * 构造会话。
     *
     * @param tokenUsed 已用 Token
     * @return 会话
     */
    private ChatSession session(int tokenUsed) {
        ChatSession session = new ChatSession();
        session.setTitle("测试会话");
        session.setTokenUsed(tokenUsed);
        session.setMessageCount(0);
        chatSessionMapper.insert(session);
        return session;
    }
}
