package com.findebate.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.findebate.chat.ChatContextBuilder;
import com.findebate.chat.ChatExecutor;
import com.findebate.chat.ChatMemoryFactory;
import com.findebate.chat.ChatMessageLog;
import com.findebate.chat.ChatPersistenceService;
import com.findebate.chat.ChatTitleService;
import com.findebate.chat.RedisChatMemoryStore;
import com.findebate.common.enums.ErrorCode;
import com.findebate.common.enums.SseEventType;
import com.findebate.common.enums.TaskStatus;
import com.findebate.common.exception.BizException;
import com.findebate.common.json.JsonCodec;
import com.findebate.mapper.AnalysisTaskMapper;
import com.findebate.mapper.ChatMaterialMapper;
import com.findebate.mapper.ChatMessageMapper;
import com.findebate.mapper.ChatSessionMapper;
import com.findebate.model.dto.ChatRequest;
import com.findebate.model.dto.GenerationOptions;
import com.findebate.model.entity.AnalysisTask;
import com.findebate.model.entity.ChatMaterial;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.regex.Pattern;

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
     * 会话 Token 上限，按增量口径累加。
     */
    private static final int MAX_TOKENS = 30000;

    /**
     * 会话消息上限，含用户与助手。
     */
    private static final int MAX_MESSAGES = 24;

    /**
     * 触发压缩的记忆条数。
     */
    private static final int COMPRESS_TRIGGER = 12;

    /**
     * 压缩后保留的原文条数。
     */
    private static final int KEEP_MESSAGES = 6;

    /**
     * 摘要最大字数。
     */
    private static final int SUMMARY_MAX_CHARS = 800;

    /**
     * 字符数换算 Token 的估算系数。
     */
    private static final double ESTIMATE_RATIO = 0.85;

    /**
     * 报告候选最多返回条数。
     */
    private static final int REPORT_LIMIT = 100;

    /**
     * 引用标记行，入库与出参共用同一份约定。
     */
    private static final Pattern REF_LINE = Pattern.compile("^【本轮引用：[^】]*】\n?");

    /**
     * 本轮未选择报告时的标记。
     */
    private static final String REF_UNSPECIFIED = "【本轮引用：未指定，沿用会话材料】\n";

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
    private ChatMaterialMapper chatMaterialMapper;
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
     * 查询会话消息，返回全量并按引用标记剥离正文。
     *
     * @param sessionId 会话主键
     * @return 消息列表
     */
    @Override
    public List<ChatMessageVO> listMessages(Long sessionId) {
        //先落库，避免刚发完的消息读不到
        chatPersistenceService.persist(sessionId);
        return chatMessageMapper.selectBySession(sessionId).stream()
                .map(item -> new ChatMessageVO(item.getId(), item.getRole(), stripReferLine(item.getContent()),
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
        List<Long> selectedIds = request.getTaskIds() == null ? List.of() : request.getTaskIds();
        if (content.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "问题不能为空");
        }
        if (selectedIds.size() > MAX_REPORTS) {
            throw new BizException(ErrorCode.PARAM_INVALID, "最多选择 " + MAX_REPORTS + " 份报告");
        }
        //生成参数校验，思考模式要求档位不低于标准档
        GenerationOptions options = GenerationOptions.of(request.getThinking(), request.getLevel());
        options.validate();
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
        //本次没选报告时沿用会话内累积的引用，新报告追加在末尾
        List<Long> merged = new ArrayList<>(chatMessageLog.lastRefers(session.getId()));
        if (merged.isEmpty()) {
            merged = new ArrayList<>(chatMessageLog.parseRefers(
                    chatMessageMapper.selectLastReferIds(session.getId())));
        }
        for (Long id : selectedIds) {
            if (!merged.contains(id)) {
                merged.add(id);
            }
        }
        if (merged.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请至少选择一份报告");
        }
        if (merged.size() > MAX_REPORTS) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "本会话最多引用 " + MAX_REPORTS + " 份报告，请新建对话");
        }
        if (!selectedIds.isEmpty()) {
            chatMessageLog.addRefers(session.getId(), StringUtils.join(selectedIds, ","));
        }
        //额度与并发校验
        if (session.getTokenUsed() >= MAX_TOKENS || session.getMessageCount() + 2 > MAX_MESSAGES) {
            throw new BizException(ErrorCode.CHAT_LIMIT_EXCEEDED, "本会话额度已用完，请新建会话");
        }
        if (!answering.add(session.getId())) {
            throw new BizException(ErrorCode.CHAT_LIMIT_EXCEEDED, "上一条回答还在进行中");
        }
        //加载报告，生成或补齐材料快照
        List<AnalysisTask> tasks = loadTasks(merged);
        MaterialResult materialResult;
        try {
            materialResult = ensureMaterials(session.getId(), tasks);
        } catch (RuntimeException e) {
            answering.remove(session.getId());
            throw e;
        }
        if (materialResult.materials().isEmpty()) {
            answering.remove(session.getId());
            throw new BizException(ErrorCode.PARAM_INVALID, "所选报告均不可用");
        }
        //记忆缺失时从数据库重建
        if (!redisChatMemoryStore.exists(session.getId())) {
            chatPersistenceService.rebuildMemory(session.getId());
        }
        ChatMemory memory = chatMemoryFactory.get(session.getId());
        List<dev.langchain4j.data.message.ChatMessage> history = new ArrayList<>(memory.messages());
        //引用标记行与问题一起入库，保证发送与记忆是同一份字节
        String question = buildReferLine(materialResult.materials(), selectedIds) + content;
        String referIds = StringUtils.join(selectedIds, ",");
        Long currentSessionId = session.getId();
        Long ledgerTaskId = materialResult.materials().getFirst().getTaskId();
        boolean firstRound = history.isEmpty() && (session.getMessageCount() == null
                || session.getMessageCount() == 0);

        //异步执行并推流
        SseEmitter emitter = new SseEmitter(180_000L);
        SseSession sseSession = new SseSession(emitter, jsonCodec);
        String material = materialResult.block();
        String summary = session.getSummary();
        int materialChars = materialResult.newChars();
        pipelineExecutor.execute(() -> answer(currentSessionId, sseSession, memory, history, material,
                summary, question, referIds, materialChars, ledgerTaskId, firstRound, options));
        return emitter;
    }

    /**
     * 执行问答并推送结果。
     *
     * @param sessionId     会话主键
     * @param sse           SSE 会话
     * @param memory        会话记忆
     * @param history       压缩前的历史消息
     * @param material      报告材料块
     * @param summary       已有历史摘要
     * @param question      带引用标记的问题
     * @param referIds      本轮引用的报告 id
     * @param materialChars 本轮新增材料字符数
     * @param ledgerTaskId  台账关联的任务主键
     * @param firstRound    是否首轮
     * @param options       生成参数
     */
    private void answer(Long sessionId, SseSession sse, ChatMemory memory,
                        List<dev.langchain4j.data.message.ChatMessage> history, String material,
                        String summary, String question, String referIds, int materialChars,
                        Long ledgerTaskId, boolean firstRound, GenerationOptions options) {
        try {
            //首轮先起标题，再生成回答
            if (firstRound) {
                chatTitleService.generate(sessionId, stripReferLine(question));
            }
            //历史过长时先压缩，压缩后的历史参与本轮问答
            String currentSummary = summary;
            int compressTokens = 0;
            if (history.size() >= COMPRESS_TRIGGER) {
                CompressResult result = compress(sessionId, memory, history, material, summary, ledgerTaskId);
                currentSummary = result.summary();
                compressTokens = result.tokens();
                history = result.history();
            }
            //问题写入记忆与待落库队列
            memory.add(UserMessage.from(question));
            chatMessageLog.append(sessionId, "user", question, referIds, 0);

            String reply = chatExecutor.chat(history, material, currentSummary, question, ledgerTaskId,
                    options, text -> sse.send(SseEventType.CHAT_DELTA, new ChatDeltaEvent(text)));

            //回答写入记忆与待落库队列，同步落库后按库里的汇总值下发
            int roundTokens = estimateTokens(materialChars + question.length() + reply.length()) + compressTokens;
            memory.add(AiMessage.from(reply));
            chatMessageLog.append(sessionId, "assistant", reply, "", roundTokens);
            chatPersistenceService.persist(sessionId);

            ChatSession latest = chatSessionMapper.selectById(sessionId);
            int tokens = latest == null || latest.getTokenUsed() == null ? roundTokens : latest.getTokenUsed();
            int messages = latest == null || latest.getMessageCount() == null ? 2 : latest.getMessageCount();
            sse.send(SseEventType.CHAT_DONE, new ChatDoneEvent(0L, roundTokens, tokens, messages,
                    compressTokens > 0));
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
     * 把较早的历史压成摘要，保留最近若干条原文。
     *
     * @param sessionId    会话主键
     * @param memory       会话记忆
     * @param history      待压缩的历史消息
     * @param material     报告材料块
     * @param summary      已有摘要
     * @param ledgerTaskId 台账关联的任务主键
     * @return 压缩结果，失败时原样返回
     */
    private CompressResult compress(Long sessionId, ChatMemory memory,
                                    List<dev.langchain4j.data.message.ChatMessage> history,
                                    String material, String summary, Long ledgerTaskId) {
        try {
            //先落库，让序号与数据库一致
            chatPersistenceService.persist(sessionId);
            int maxSeq = chatMessageMapper.selectMaxSeq(sessionId);
            String compressed = chatExecutor.compress(history, material, summary, ledgerTaskId);
            if (StringUtils.isBlank(compressed)) {
                return new CompressResult(summary, 0, history);
            }
            //摘要与覆盖序号写回会话
            String stored = StringUtils.trim(compressed);
            if (stored.length() > SUMMARY_MAX_CHARS) {
                stored = stored.substring(0, SUMMARY_MAX_CHARS);
            }
            int cutoff = Math.max(0, maxSeq - KEEP_MESSAGES);
            ChatSession patch = new ChatSession();
            patch.setId(sessionId);
            patch.setSummary(stored);
            patch.setSummarySeq(cutoff);
            chatSessionMapper.updateById(patch);
            //记忆裁剪到最近若干条
            List<dev.langchain4j.data.message.ChatMessage> kept = new ArrayList<>(
                    history.subList(history.size() - KEEP_MESSAGES, history.size()));
            memory.set(kept);
            log.info("会话已压缩，sessionId={}，cutoff={}，summaryLength={}", sessionId, cutoff, stored.length());
            return new CompressResult(stored, estimateTokens(compressed.length()), kept);
        } catch (RuntimeException e) {
            log.warn("会话压缩失败，按原历史继续，sessionId={}，reason={}", sessionId, e.getMessage());
            return new CompressResult(summary, 0, history);
        }
    }

    /**
     * 按引用顺序加载可用报告。
     *
     * @param taskIds 报告任务主键，按引用顺序
     * @return 可用任务列表
     */
    private List<AnalysisTask> loadTasks(List<Long> taskIds) {
        List<AnalysisTask> tasks = new ArrayList<>();
        for (Long taskId : taskIds) {
            AnalysisTask task = analysisTaskMapper.selectById(taskId);
            if (task != null && task.getStatus() == TaskStatus.COMPLETED
                    && StringUtils.isNotBlank(task.getReportJson())) {
                tasks.add(task);
            }
        }
        return tasks;
    }

    /**
     * 补齐会话材料快照，返回整块材料与本轮新增字符数。
     *
     * @param sessionId 会话主键
     * @param tasks     本轮可用的报告
     * @return 材料结果
     */
    private MaterialResult ensureMaterials(Long sessionId, List<AnalysisTask> tasks) {
        List<ChatMaterial> existing = chatMaterialMapper.selectBySession(sessionId);
        Set<Long> known = new HashSet<>();
        for (ChatMaterial material : existing) {
            known.add(material.getTaskId());
        }
        int next = chatMaterialMapper.selectMaxSeqNo(sessionId);
        int newChars = 0;
        boolean added = false;
        //只为本会话未收录的报告新建快照，编号按首次引用顺序递增
        for (AnalysisTask task : tasks) {
            if (known.contains(task.getId())) {
                continue;
            }
            String label = chatContextBuilder.label(next + 1, task);
            String body = chatContextBuilder.buildOne(task, label);
            if (body == null) {
                continue;
            }
            next++;
            ChatMaterial material = new ChatMaterial();
            material.setSessionId(sessionId);
            material.setTaskId(task.getId());
            material.setSeqNo(next);
            material.setLabel(label);
            material.setContent(body);
            chatMaterialMapper.insertIgnore(material);
            newChars += body.length();
            added = true;
        }
        List<ChatMaterial> materials = added ? chatMaterialMapper.selectBySession(sessionId) : existing;
        return new MaterialResult(chatContextBuilder.buildBlock(materials), newChars, materials);
    }

    /**
     * 生成本轮引用标记行。
     *
     * @param materials   会话材料快照
     * @param selectedIds 本轮选择的报告 id
     * @return 标记行，未选择时给出未指定标记
     */
    private String buildReferLine(List<ChatMaterial> materials, List<Long> selectedIds) {
        if (selectedIds.isEmpty()) {
            return REF_UNSPECIFIED;
        }
        List<String> labels = new ArrayList<>();
        for (ChatMaterial material : materials) {
            if (selectedIds.contains(material.getTaskId())) {
                labels.add(material.getLabel());
            }
        }
        if (labels.isEmpty()) {
            return REF_UNSPECIFIED;
        }
        return "【本轮引用：" + String.join("、", labels) + "】\n";
    }

    /**
     * 剥离引用标记行。
     *
     * @param text 消息正文
     * @return 展示正文
     */
    private String stripReferLine(String text) {
        if (text == null) {
            return "";
        }
        return REF_LINE.matcher(text).replaceFirst("");
    }

    /**
     * 按字符数估算用量，只用于会话额度控制。
     *
     * @param chars 字符数
     * @return 估算 Token
     */
    private int estimateTokens(int chars) {
        return Math.max((int) Math.ceil(chars * ESTIMATE_RATIO), 1);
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
                MAX_TOKENS, MAX_MESSAGES, StringUtils.isNotBlank(session.getSummary()));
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
        chatMaterialMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ChatMaterial>()
                .eq(ChatMaterial::getSessionId, sessionId));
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

    /**
     * 材料结果。
     *
     * @param block     整块材料
     * @param newChars  本轮新增材料字符数
     * @param materials 会话材料快照
     */
    private record MaterialResult(String block, int newChars, List<ChatMaterial> materials) {
    }

    /**
     * 压缩结果。
     *
     * @param summary 摘要，压缩失败时为原值
     * @param tokens  压缩用量
     * @param history 参与本轮问答的历史
     */
    private record CompressResult(String summary, int tokens,
                                  List<dev.langchain4j.data.message.ChatMessage> history) {
    }
}
