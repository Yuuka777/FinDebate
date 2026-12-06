package com.findebate.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.findebate.chat.ChatContextBuilder;
import com.findebate.chat.ChatMemoryFactory;
import com.findebate.chat.ChatMessageLog;
import com.findebate.chat.ChatPersistenceService;
import com.findebate.chat.ChatTitleService;
import com.findebate.chat.RedisChatMemoryStore;
import com.findebate.chat.ChatExecutor;
import com.findebate.common.enums.ErrorCode;
import com.findebate.common.enums.SseEventType;
import com.findebate.common.enums.TaskStatus;
import com.findebate.common.exception.BizException;
import com.findebate.common.json.JsonCodec;
import com.findebate.mapper.AnalysisTaskMapper;
import com.findebate.mapper.ChatMessageMapper;
import com.findebate.mapper.ChatSessionMapper;
import com.findebate.model.dto.ChatRequest;
import com.findebate.model.entity.AnalysisTask;
import com.findebate.model.entity.ChatMessage;
import com.findebate.model.entity.ChatSession;
import com.findebate.model.sse.ChatDeltaEvent;
import com.findebate.model.sse.ChatDoneEvent;
import com.findebate.model.sse.ChatErrorEvent;
import com.findebate.model.vo.ChatMessageVO;
import com.findebate.model.vo.ChatReportVO;
import com.findebate.model.vo.ChatSessionVO;
import com.findebate.service.ChatService;
import com.findebate.sse.SseSession;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.ChatMemory;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;

/**
 * 报告对话实现。
 */
@Slf4j
@Service
public class ChatServiceImpl implements ChatService {

    /**
     * 单轮最多引用的报告数。
     */
    private static final int MAX_REPORTS = 5;

    /**
     * 会话默认标题。
     */
    private static final String DEFAULT_TITLE = "新对话";

    /**
     * 会话 Token 上限。
     */
    private static final int MAX_TOKENS = 15000;

    /**
     * 会话消息上限，含用户与助手。
     */
    private static final int MAX_MESSAGES = 10;

    /**
     * 报告候选最多返回条数。
     */
    private static final int REPORT_LIMIT = 100;

    /**
     * 时间格式。
     */
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * 正在回答的会话，防止并发提交。
     */
    private final Set<Long> answering = ConcurrentHashMap.newKeySet();

    @Resource
    private ChatSessionMapper chatSessionMapper;
    @Resource
    private ChatMessageMapper chatMessageMapper;
    @Resource
    private AnalysisTaskMapper analysisTaskMapper;
    @Resource
    private ChatContextBuilder chatContextBuilder;
    @Resource
    private ChatExecutor chatExecutor;
    @Resource
    private ChatMemoryFactory chatMemoryFactory;
    @Resource
    private ChatMessageLog chatMessageLog;
    @Resource
    private ChatPersistenceService chatPersistenceService;
    @Resource
    private RedisChatMemoryStore redisChatMemoryStore;
    @Resource
    private ChatTitleService chatTitleService;
    @Resource
    private JsonCodec jsonCodec;
    @Resource(name = "pipelineExecutor")
    private ExecutorService pipelineExecutor;

    /**
     * 查询可引用的报告，只返回已完成且有报告内容的任务。
     *
     * @param keyword 关键词
     * @return 报告列表
     */
    @Override
    public List<ChatReportVO> listReports(String keyword) {
        LambdaQueryWrapper<AnalysisTask> query = new LambdaQueryWrapper<>();
        query.eq(AnalysisTask::getStatus, TaskStatus.COMPLETED)
                .isNotNull(AnalysisTask::getReportJson)
                .orderByDesc(AnalysisTask::getId)
                .last("LIMIT " + REPORT_LIMIT);
        if (StringUtils.isNotBlank(keyword)) {
            query.and(wrapper -> wrapper.like(AnalysisTask::getTaskName, keyword)
                    .or().like(AnalysisTask::getCompanyName, keyword)
                    .or().like(AnalysisTask::getCompanyCode, keyword));
        }
        List<ChatReportVO> reports = new ArrayList<>();
        for (AnalysisTask task : analysisTaskMapper.selectList(query)) {
            reports.add(new ChatReportVO(task.getId(), task.getTaskName(), task.getCompanyName(),
                    task.getCompanyCode(), task.getFinalConclusion() == null ? null : task.getFinalConclusion().name(),
                    task.getFinalConclusion() == null ? null : task.getFinalConclusion().getDisplayName(),
                    task.getFinishTime() == null ? null : task.getFinishTime().format(TIME_FORMAT)));
        }
        return reports;
    }

    /**
     * 新建会话。
     *
     * @return 会话信息
     */
    @Override
    public ChatSessionVO createSession() {
        ChatSession session = new ChatSession();
        session.setTitle(DEFAULT_TITLE);
        session.setTokenUsed(0);
        session.setMessageCount(0);
        chatSessionMapper.insert(session);
        //新会话从 1 开始编号
        chatMessageLog.resetSeq(session.getId(), 0);
        return toSessionVO(chatSessionMapper.selectById(session.getId()));
    }

    /**
     * 查询会话信息。
     *
     * @param sessionId 会话主键
     * @return 会话信息
     */
    @Override
    public ChatSessionVO getSession(Long sessionId) {
        ChatSession session = chatSessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BizException(ErrorCode.TASK_NOT_FOUND, "会话不存在：" + sessionId);
        }
        return toSessionVO(session);
    }

    /**
     * 查询会话消息。
     *
     * @param sessionId 会话主键
     * @return 消息列表
     */
    @Override
    public List<ChatMessageVO> listMessages(Long sessionId) {
        //先落库，避免刚发完的消息读不到
        chatPersistenceService.persist(sessionId);
        return chatMessageMapper.selectRecent(sessionId, MAX_MESSAGES).stream()
                .map(item -> new ChatMessageVO(item.getId(), item.getRole(), item.getContent(),
                        item.getReferTaskIds(), item.getTokenUsed() == null ? 0 : item.getTokenUsed()))
                .toList();
    }

    /**
     * 发送一轮提问。
     *
     * @param sessionId 会话主键
     * @param request   提问内容与引用报告
     * @return SSE 连接
     */
    @Override
    public SseEmitter send(Long sessionId, ChatRequest request) {
        //校验问题
        String content = StringUtils.trimToEmpty(request.getContent());
        List<Long> requestIds = request.getTaskIds() == null ? List.of() : request.getTaskIds();
        if (content.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "问题不能为空");
        }
        if (requestIds.size() > MAX_REPORTS) {
            throw new BizException(ErrorCode.PARAM_INVALID, "最多选择 " + MAX_REPORTS + " 份报告");
        }
        //会话不存在时自动新建
        ChatSession session = sessionId == null ? null : chatSessionMapper.selectById(sessionId);
        if (session == null) {
            session = new ChatSession();
            session.setTitle(DEFAULT_TITLE);
            session.setTokenUsed(0);
            session.setMessageCount(0);
            chatSessionMapper.insert(session);
            chatMessageLog.resetSeq(session.getId(), 0);
        }
        //本次没选报告时沿用会话里最近一次的引用
        List<Long> taskIds = requestIds;
        if (taskIds.isEmpty()) {
            taskIds = chatMessageLog.lastRefers(session.getId());
            if (taskIds.isEmpty()) {
                taskIds = chatMessageLog.parseRefers(
                        chatMessageMapper.selectLastReferIds(session.getId()));
            }
            if (taskIds.isEmpty()) {
                throw new BizException(ErrorCode.PARAM_INVALID, "请至少选择一份报告");
            }
        } else {
            chatMessageLog.saveLastRefers(session.getId(), StringUtils.join(taskIds, ","));
        }
        //额度与并发校验
        if (session.getTokenUsed() >= MAX_TOKENS || session.getMessageCount() + 2 > MAX_MESSAGES) {
            throw new BizException(ErrorCode.CHAT_LIMIT_EXCEEDED, "本会话额度已用完，请新建会话");
        }
        if (!answering.add(session.getId())) {
            throw new BizException(ErrorCode.CHAT_LIMIT_EXCEEDED, "上一条回答还在进行中");
        }
        //加载报告，缺失的剔除
        List<AnalysisTask> tasks = new ArrayList<>();
        for (Long taskId : taskIds) {
            AnalysisTask task = analysisTaskMapper.selectById(taskId);
            if (task != null && task.getStatus() == TaskStatus.COMPLETED
                    && StringUtils.isNotBlank(task.getReportJson())) {
                tasks.add(task);
            }
        }
        if (tasks.isEmpty()) {
            answering.remove(session.getId());
            throw new BizException(ErrorCode.PARAM_INVALID, "所选报告均不可用");
        }
        //记忆缺失时从数据库重建
        if (!redisChatMemoryStore.exists(session.getId())) {
            chatPersistenceService.rebuildMemory(session.getId());
        }
        ChatMemory memory = chatMemoryFactory.get(session.getId());
        List<dev.langchain4j.data.message.ChatMessage> history = new ArrayList<>(memory.messages());
        //当前问题写入记忆与待落库队列
        memory.add(UserMessage.from(content));
        String referIds = StringUtils.join(tasks.stream().map(AnalysisTask::getId).toList(), ",");
        chatMessageLog.append(session.getId(), "user", content, referIds, 0);

        //异步执行并推流
        SseEmitter emitter = new SseEmitter(180_000L);
        SseSession sseSession = new SseSession(emitter, jsonCodec);
        Long currentSessionId = session.getId();
        boolean firstRound = history.isEmpty() && (session.getMessageCount() == null
                || session.getMessageCount() == 0);
        pipelineExecutor.execute(() -> answer(currentSessionId, sseSession, tasks, memory, history, content,
                firstRound));
        return emitter;
    }

    /**
     * 执行问答并推送结果。
     *
     * @param sessionId 会话主键
     * @param sse       SSE 会话
     * @param tasks     引用报告
     * @param history   历史消息
     * @param content   用户问题
     */
    private void answer(Long sessionId, SseSession sse, List<AnalysisTask> tasks, ChatMemory memory,
                        List<dev.langchain4j.data.message.ChatMessage> history, String content,
                        boolean firstRound) {
        Long ledgerTaskId = tasks.getFirst().getId();
        try {
            //首轮先起标题，再生成回答
            if (firstRound) {
                chatTitleService.generate(sessionId, content);
            }
            String material = chatContextBuilder.build(tasks);
            String reply = chatExecutor.chat(history, material, content, ledgerTaskId,
                    text -> sse.send(SseEventType.CHAT_DELTA, new ChatDeltaEvent(text)));

            //回答写入记忆与待落库队列，随后异步落库
            int roundTokens = estimateTokens(material, content, reply);
            memory.add(AiMessage.from(reply));
            chatMessageLog.append(sessionId, "assistant", reply, "", roundTokens);
            pipelineExecutor.execute(() -> chatPersistenceService.persist(sessionId));

            ChatSession latest = chatSessionMapper.selectById(sessionId);
            int tokens = (latest == null || latest.getTokenUsed() == null ? 0 : latest.getTokenUsed())
                    + roundTokens;
            int messages = (latest == null || latest.getMessageCount() == null ? 0
                    : latest.getMessageCount()) + 2;
            sse.send(SseEventType.CHAT_DONE, new ChatDoneEvent(0L, roundTokens, tokens, messages));
            sse.complete();
            log.info("对话完成，sessionId={}，tokens={}", sessionId, tokens);
        } catch (RuntimeException e) {
            log.warn("对话失败，sessionId={}，reason={}", sessionId, e.getMessage());
            sse.send(SseEventType.ERROR, new ChatErrorEvent(
                    e instanceof BizException biz ? biz.getErrorCode().name() : ErrorCode.LLM_CALL_FAILED.name(),
                    e.getMessage()));
            sse.complete();
        } finally {
            answering.remove(sessionId);
        }
    }

    /**
     * 估算本轮用量，真实值已写入台账，这里只用于会话额度控制。
     *
     * @param material 材料
     * @param question 问题
     * @param reply    回答
     * @return 估算 Token
     */
    private int estimateTokens(String material, String question, String reply) {
        int chars = StringUtils.length(material) + StringUtils.length(question) + StringUtils.length(reply);
        return Math.max((int) Math.ceil(chars * 0.85), 1);
    }

    /**
     * 会话实体转出参。
     *
     * @param session 会话
     * @return 出参
     */
    private ChatSessionVO toSessionVO(ChatSession session) {
        return new ChatSessionVO(session.getId(), session.getTitle(),
                session.getTokenUsed() == null ? 0 : session.getTokenUsed(),
                session.getMessageCount() == null ? 0 : session.getMessageCount(),
                MAX_TOKENS, MAX_MESSAGES);
    }

    /**
     * 查询最近会话列表。
     *
     * @return 会话列表，按更新时间倒序
     */
    @Override
    public List<ChatSessionVO> listSessions() {
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ChatSession> query =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        query.ne(ChatSession::getTitle, DEFAULT_TITLE).orderByDesc(ChatSession::getUpdateTime).last("LIMIT 30");
        return chatSessionMapper.selectList(query).stream().map(this::toSessionVO).toList();
    }

    /**
     * 删除会话及其消息。
     *
     * @param sessionId 会话主键
     */
    @Override
    public void deleteSession(Long sessionId) {
        ChatSession session = chatSessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BizException(ErrorCode.TASK_NOT_FOUND, "会话不存在：" + sessionId);
        }
        chatMessageMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, sessionId));
        chatSessionMapper.deleteById(sessionId);
        chatMessageLog.clear(sessionId);
        redisChatMemoryStore.deleteMessages(sessionId);
        log.info("会话已删除，sessionId={}", sessionId);
    }

    /**
     * 修改会话标题。
     *
     * @param sessionId 会话主键
     * @param title     新标题
     * @return 会话信息
     */
    @Override
    public ChatSessionVO renameSession(Long sessionId, String title) {
        ChatSession session = chatSessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BizException(ErrorCode.TASK_NOT_FOUND, "会话不存在：" + sessionId);
        }
        String cleaned = StringUtils.trimToEmpty(title);
        if (cleaned.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "标题不能为空");
        }
        session.setTitle(StringUtils.abbreviate(cleaned, 20));
        chatSessionMapper.updateById(session);
        return toSessionVO(chatSessionMapper.selectById(sessionId));
    }
}
