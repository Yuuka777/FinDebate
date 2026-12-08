package com.findebate.pipeline;

import com.findebate.agent.DebateAgent;
import com.findebate.agent.DebateAgentFactory;
import com.findebate.agent.DebateParser;
import com.findebate.common.enums.DebateSide;
import com.findebate.common.json.JsonCodec;
import com.findebate.llm.TaskBudget;
import com.findebate.llm.TaskChatModelFactory;
import com.findebate.mapper.DebateRecordMapper;
import com.findebate.model.entity.DebateRecord;
import com.findebate.model.vo.DebateVO;
import com.findebate.model.vo.PerspectiveVO;
import dev.langchain4j.model.chat.ChatModel;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/**
 * 辩论执行器，多空双方并行论证，完成一方回调一次。
 */
@Slf4j
@Component
public class DebateExecutor {

    /**
     * 失败原因最大字符数。
     */
    private static final int ERROR_MAX_LENGTH = 120;

    @Resource
    private TaskChatModelFactory chatModelFactory;
    @Resource
    private DebateAgentFactory agentFactory;
    @Resource
    private DebateParser debateParser;
    @Resource
    private DebateRecordMapper debateRecordMapper;
    @Resource
    private JsonCodec jsonCodec;
    @Resource
    private ExecutorService pipelineExecutor;

    /**
     * 执行一轮辩论。
     *
     * @param taskId      任务主键
     * @param companyName 公司名称
     * @param focus       分歧判定结果
     * @param budget      任务预算
     * @param onSide      单方完成回调，用于推送事件
     * @return 辩论结果
     */
    public DebateVO execute(Long taskId, String companyName, DebateFocus focus, TaskBudget budget,
                            Consumer<DebateSideResult> onSide) {
        //记录辩论前的用量，用于计算本轮消耗
        int before = budget.used();
        //多空双方并行，完成一方回调一次
        CompletableFuture<DebateSideResult> bullFuture = CompletableFuture
                .supplyAsync(() -> argue(DebateSide.BULL, focus.highView(), companyName, focus.focus(), budget),
                        pipelineExecutor)
                .handle((result, error) -> notifySide(onSide, DebateSide.BULL, focus.highView(), result, error));
        CompletableFuture<DebateSideResult> bearFuture = CompletableFuture
                .supplyAsync(() -> argue(DebateSide.BEAR, focus.lowView(), companyName, focus.focus(), budget),
                        pipelineExecutor)
                .handle((result, error) -> notifySide(onSide, DebateSide.BEAR, focus.lowView(), result, error));
        //等待双方结束
        DebateSideResult bull = bullFuture.join();
        DebateSideResult bear = bearFuture.join();
        int tokenUsed = budget.used() - before;
        //落库
        save(taskId, focus, bull, bear, tokenUsed);
        //记录结果
        log.info("辩论完成，taskId={}，bullArgs={}，bearArgs={}，tokens={}",
                taskId, bull.args().size(), bear.args().size(), tokenUsed);
        //组装出参
        return new DebateVO(true, focus.triggerReason(), focus.focus(),
                bull.name(), bull.score(), bull.args(),
                bear.name(), bear.score(), bear.args(), tokenUsed);
    }

    /**
     * 查询任务已保存的辩论记录。
     *
     * @param taskId 任务主键
     * @return 辩论结果，没有记录时返回 null
     */
    public DebateVO find(Long taskId) {
        //读取记录
        DebateRecord record = debateRecordMapper.selectByTaskId(taskId);
        if (record == null) {
            return null;
        }
        //还原双方论据
        String[] bullArgs = jsonCodec.parse(record.getBullArgs(), String[].class);
        String[] bearArgs = jsonCodec.parse(record.getBearArgs(), String[].class);
        return new DebateVO(true, record.getTriggerReason(), record.getFocus(),
                null, null, List.of(bullArgs), null, null, List.of(bearArgs), record.getTokenUsed());
    }

    /**
     * 执行单方论证。
     *
     * @param side        辩论立场
     * @param view        该方对应的视角
     * @param companyName 公司名称
     * @param focus       争议焦点
     * @param budget      任务预算
     * @return 单方结果
     */
    private DebateSideResult argue(DebateSide side, PerspectiveVO view, String companyName,
                                   String focus, TaskBudget budget) {
        long start = System.currentTimeMillis();
        //装配模型与 Agent
        ChatModel model = chatModelFactory.debateModel(budget, side, budget.options());
        DebateAgent agent = agentFactory.create(side, model, companyName, focus);
        //调用模型并解析
        String raw = agent.argue(ownView(view));
        List<String> args = debateParser.parse(raw);
        long elapsedMs = System.currentTimeMillis() - start;
        return new DebateSideResult(side, view.name(), view.score(), args, elapsedMs, false, null);
    }

    /**
     * 回调单方结果，失败时转为失败结果。
     *
     * @param onSide 完成回调
     * @param side   辩论立场
     * @param view   对应视角
     * @param result 成功结果
     * @param error  异常
     * @return 最终结果
     */
    private DebateSideResult notifySide(Consumer<DebateSideResult> onSide, DebateSide side, PerspectiveVO view,
                                        DebateSideResult result, Throwable error) {
        //失败时构造带原因的结果
        DebateSideResult resolved = error == null ? result : failed(side, view, error);
        if (error != null) {
            log.warn("辩论失败，side={}，reason={}", side, error.getMessage());
        }
        //推送结果
        onSide.accept(resolved);
        return resolved;
    }

    /**
     * 构造失败结果。
     *
     * @param side  辩论立场
     * @param view  对应视角
     * @param error 异常
     * @return 失败结果
     */
    private DebateSideResult failed(DebateSide side, PerspectiveVO view, Throwable error) {
        String reason = error.getCause() == null ? error.getMessage() : error.getCause().getMessage();
        return new DebateSideResult(side, view.name(), view.score(), List.of(),
                0L, true, StringUtils.abbreviate(StringUtils.defaultString(reason), ERROR_MAX_LENGTH));
    }

    /**
     * 把视角结果整理成辩论材料。
     *
     * @param view 视角结果
     * @return 己方材料文本
     */
    private String ownView(PerspectiveVO view) {
        StringBuilder builder = new StringBuilder();
        builder.append("视角：").append(view.name()).append("（").append(view.score()).append(" 分）\n");
        for (String argument : view.arguments()) {
            builder.append("- ").append(argument).append("\n");
        }
        return builder.toString();
    }

    /**
     * 写入辩论记录。
     *
     * @param taskId    任务主键
     * @param focus     分歧判定结果
     * @param bull      多方结果
     * @param bear      空方结果
     * @param tokenUsed 本轮消耗
     */
    private void save(Long taskId, DebateFocus focus, DebateSideResult bull, DebateSideResult bear, int tokenUsed) {
        //组装实体
        DebateRecord record = new DebateRecord();
        record.setTaskId(taskId);
        record.setFocus(focus.focus());
        record.setTriggerReason(focus.triggerReason());
        record.setBullArgs(jsonCodec.toJson(bull.args()));
        record.setBearArgs(jsonCodec.toJson(bear.args()));
        record.setTokenUsed(tokenUsed);
        //按任务唯一键覆盖写入
        debateRecordMapper.upsert(record);
    }
}
