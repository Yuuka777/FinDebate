package com.findebate.controller;

import com.findebate.common.result.ApiResult;
import com.findebate.model.dto.ChatRequest;
import com.findebate.model.dto.RenameChatTitleRequest;
import com.findebate.model.vo.ChatMessageVO;
import com.findebate.model.vo.ChatReportVO;
import com.findebate.model.vo.ChatSessionVO;
import com.findebate.service.ChatService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * 报告对话接口。
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {

    @Resource
    private ChatService chatService;

    /**
     * 查询可引用的报告。
     *
     * @param keyword 关键词，可为空
     * @return 报告列表
     */
    @GetMapping("/reports")
    public ApiResult<List<ChatReportVO>> reports(@RequestParam(required = false) String keyword) {
        return ApiResult.success(chatService.listReports(keyword));
    }

    /**
     * 查询最近会话。
     *
     * @return 会话列表
     */
    @GetMapping("/sessions")
    public ApiResult<List<ChatSessionVO>> sessions() {
        return ApiResult.success(chatService.listSessions());
    }

    /**
     * 新建会话。
     *
     * @return 会话信息
     */
    @PostMapping("/sessions")
    public ApiResult<ChatSessionVO> createSession() {
        return ApiResult.success(chatService.createSession());
    }

    /**
     * 查询会话信息。
     *
     * @param id 会话主键
     * @return 会话信息
     */
    @GetMapping("/sessions/{id}")
    public ApiResult<ChatSessionVO> session(@PathVariable Long id) {
        return ApiResult.success(chatService.getSession(id));
    }

    /**
     * 删除会话。
     *
     * @param id 会话主键
     * @return 空响应
     */
    @org.springframework.web.bind.annotation.DeleteMapping("/sessions/{id}")
    public ApiResult<Void> deleteSession(@PathVariable Long id) {
        chatService.deleteSession(id);
        return ApiResult.success(null);
    }

    /**
     * 修改会话标题。
     *
     * @param id      会话主键
     * @param request 标题请求
     * @return 会话信息
     */
    @PutMapping("/sessions/{id}/title")
    public ApiResult<ChatSessionVO> renameSession(@PathVariable Long id,
                                                  @Valid @RequestBody RenameChatTitleRequest request) {
        return ApiResult.success(chatService.renameSession(id, request.getTitle()));
    }

    /**
     * 查询会话消息。
     *
     * @param sessionId 会话主键
     * @return 消息列表
     */
    @GetMapping("/messages")
    public ApiResult<List<ChatMessageVO>> messages(@RequestParam Long sessionId) {
        return ApiResult.success(chatService.listMessages(sessionId));
    }

    /**
     * 发送一轮提问，流式返回。
     *
     * @param request 提问内容与引用报告
     * @return SSE 连接
     */
    @PostMapping("/messages")
    public SseEmitter send(@Valid @RequestBody ChatRequest request) {
        log.info("对话提问，sessionId={}，reports={}", request.getSessionId(),
                request.getTaskIds() == null ? 0 : request.getTaskIds().size());
        return chatService.send(request.getSessionId(), request);
    }
}
