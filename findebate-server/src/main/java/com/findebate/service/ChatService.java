package com.findebate.service;

import com.findebate.model.dto.ChatRequest;
import com.findebate.model.vo.ChatMessageVO;
import com.findebate.model.vo.ChatReportVO;
import com.findebate.model.vo.ChatSessionVO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * 报告对话业务。
 */
public interface ChatService {

    /**
     * 查询可引用的报告。
     *
     * @param keyword 任务名或公司名关键词，可为空
     * @return 报告列表，最多 100 条
     */
    List<ChatReportVO> listReports(String keyword);

    /**
     * 新建会话。
     *
     * @return 会话信息
     */
    ChatSessionVO createSession();

    /**
     * 查询会话信息。
     *
     * @param sessionId 会话主键
     * @return 会话信息
     */
    ChatSessionVO getSession(Long sessionId);

    /**
     * 查询会话消息。
     *
     * @param sessionId 会话主键
     * @return 消息列表，按时间升序
     */
    List<ChatMessageVO> listMessages(Long sessionId);

    /**
     * 发送一轮提问，以 SSE 流式返回。
     *
     * @param sessionId 会话主键，为空时新建
     * @param request   提问内容与引用报告
     * @return SSE 连接
     */
    SseEmitter send(Long sessionId, ChatRequest request);

    /**
     * 查询最近的会话列表。
     *
     * @return 会话列表
     */
    List<ChatSessionVO> listSessions();

    /**
     * 删除会话及其消息。
     *
     * @param sessionId 会话主键
     */
    void deleteSession(Long sessionId);

    /**
     * 修改会话标题。
     *
     * @param sessionId 会话主键
     * @param title     新标题
     * @return 会话信息
     */
    ChatSessionVO renameSession(Long sessionId, String title);
}
