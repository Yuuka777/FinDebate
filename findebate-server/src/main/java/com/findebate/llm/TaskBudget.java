package com.findebate.llm;

import com.findebate.common.enums.Stage;
import com.findebate.model.dto.GenerationOptions;
import com.findebate.properties.BudgetProperties;
import dev.langchain4j.model.output.TokenUsage;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 单任务的 Token 预算，记录总量与分阶段用量。
 */
public class TaskBudget {

    /**
     * 所属任务主键，台账写入用。
     */
    private final Long taskId;

    /**
     * 预算配置。
     */
    private final BudgetProperties properties;

    /**
     * 本次运行的生成参数。
     */
    private final GenerationOptions options;

    /**
     * 全任务累计用量。
     */
    private final AtomicInteger totalUsed = new AtomicInteger();

    /**
     * 分阶段累计用量，四个视角并行写入。
     */
    private final Map<Stage, AtomicInteger> stageUsed = new ConcurrentHashMap<>();

    /**
     * 是否已触发熔断。
     */
    private final AtomicBoolean exhausted = new AtomicBoolean(false);

    /**
     * 构造任务预算，使用默认生成参数。
     *
     * @param taskId     任务主键
     * @param properties 预算配置
     */
    public TaskBudget(Long taskId, BudgetProperties properties) {
        this(taskId, properties, GenerationOptions.defaults());
    }

    /**
     * 构造任务预算。
     *
     * @param taskId     任务主键
     * @param properties 预算配置
     * @param options    生成参数
     */
    public TaskBudget(Long taskId, BudgetProperties properties, GenerationOptions options) {
        this.taskId = taskId;
        this.properties = properties;
        this.options = options == null ? GenerationOptions.defaults() : options;
    }

    /**
     * 构造不关联任务的预算，供单元测试使用。
     *
     * @param properties 预算配置
     */
    public TaskBudget(BudgetProperties properties) {
        this(null, properties);
    }

    /**
     * 获取生成参数。
     *
     * @return 生成参数
     */
    public GenerationOptions options() {
        return options;
    }

    /**
     * 按生成参数放大配置里的额定值。
     *
     * @param base 配置值
     * @return 实际可用值
     */
    public int limit(int base) {
        return (int) Math.round(base * options.budgetScale());
    }

    /**
     * 获取所属任务主键。
     *
     * @return 任务主键
     */
    public Long getTaskId() {
        return taskId;
    }

    /**
     * 累加一次调用的用量，达到熔断阈值时标记耗尽。
     *
     * @param stage 调用阶段
     * @param usage Token 用量
     */
    public void add(Stage stage, TokenUsage usage) {
        if (usage == null || usage.totalTokenCount() == null) {
            return;
        }
        //累加总量与阶段用量
        int tokens = usage.totalTokenCount();
        totalUsed.addAndGet(tokens);
        stageUsed.computeIfAbsent(stage, key -> new AtomicInteger()).addAndGet(tokens);
        //达到阈值后停止后续调用
        if (totalUsed.get() >= fuseThreshold()) {
            exhausted.set(true);
        }
    }

    /**
     * 查询全任务已用 Token。
     *
     * @return 已用 Token
     */
    public int used() {
        return totalUsed.get();
    }

    /**
     * 查询指定阶段已用 Token。
     *
     * @param stage 调用阶段
     * @return 该阶段已用 Token
     */
    public int stageUsed(Stage stage) {
        AtomicInteger used = stageUsed.get(stage);
        return used == null ? 0 : used.get();
    }

    /**
     * 查询剩余可用 Token。
     *
     * @return 剩余 Token，不会小于 0
     */
    public int remaining() {
        return Math.max(limit(properties.getTotalTokens()) - totalUsed.get(), 0);
    }

    /**
     * 判断是否已熔断。
     *
     * @return 已熔断时为 true
     */
    public boolean isExhausted() {
        return exhausted.get();
    }

    /**
     * 主动标记熔断，预检发现额度不足时调用。
     */
    public void markExhausted() {
        exhausted.set(true);
    }

    /**
     * 计算熔断阈值。
     *
     * @return 触发熔断的 Token 数
     */
    public int fuseThreshold() {
        return (int) Math.floor(limit(properties.getTotalTokens()) * properties.getFuseRatio());
    }
}
