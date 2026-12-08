package com.findebate.chat;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 对话业务校验测试，模型与标题生成用替身。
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

    @MockitoBean
    private ChatExecutor chatExecutor;
    @MockitoBean
    private ChatTitleService chatTitleService;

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
        ChatSession session = session(30000);
        ChatRequest request = new ChatRequest();
        request.setSessionId(session.getId());
        request.setContent("再问一次");
        request.setTaskIds(List.of(1L));

        BizException error = assertThrows(BizException.class,
                () -> chatService.send(session.getId(), request));
        assertTrue(error.getMessage().contains("额度已用完"));
    }

    /**
     * 验证从未引用过报告时，不选报告被拒绝。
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
     * 验证首轮带过报告后，追问可以不选报告。
     *
     * @throws Exception 等待异步回答完成
     */
    @Test
    void shouldReuseReportsAfterFirstRound() throws Exception {
        AnalysisTask report = analysisTaskMapper.selectList(new LambdaQueryWrapper<AnalysisTask>()
                        .eq(AnalysisTask::getStatus, TaskStatus.COMPLETED)
                        .isNotNull(AnalysisTask::getReportJson)
                        .last("LIMIT 1"))
                .stream().findFirst().orElse(null);
        if (report == null) {
            return;
        }
        when(chatExecutor.chat(any(), any(), any(), any(), any(), any(), any())).thenReturn("模拟回答");

        ChatSession session = session(0);
        ChatRequest first = new ChatRequest();
        first.setSessionId(session.getId());
        first.setContent("首轮提问");
        first.setTaskIds(List.of(report.getId()));
        chatService.send(session.getId(), first);
        Thread.sleep(1500);

        ChatRequest second = new ChatRequest();
        second.setSessionId(session.getId());
        second.setContent("继续追问，不选报告");
        assertNotNull(chatService.send(session.getId(), second));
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
