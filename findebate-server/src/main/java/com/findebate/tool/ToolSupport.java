package com.findebate.tool;

import com.findebate.common.json.JsonCodec;
import com.findebate.properties.BudgetProperties;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 工具结果渲染：按档位精简，交给模型的内容始终是合法 JSON。
 */
@Slf4j
@Component
public class ToolSupport {

    /**
     * 精简后保留的指标个数。
     */
    private static final int KEEP_VALUES = 2;

    /**
     * 指标名称保留的最大字符数。
     */
    private static final int LABEL_MAX_LENGTH = 12;

    /**
     * 最简形态的说明文案。
     */
    private static final String SLIM_NOTE = "结果过大，仅保留核心指标";

    /**
     * 调用次数用尽时的结果名称。
     */
    private static final String LIMIT_RESULT = "TOOL_LIMIT_REACHED";

    @Resource
    private JsonCodec jsonCodec;
    @Resource
    private BudgetProperties budgetProperties;

    /**
     * 渲染工具结果，超过字符上限时逐级精简而非截断字符串。
     *
     * @param full 完整结果
     * @return 合法 JSON 字符串
     */
    public String render(ToolResult full) {
        int maxChars = budgetProperties.getToolResultMaxChars();
        //按档位依次尝试，命中上限即返回
        for (ToolResult candidate : candidates(full)) {
            String json = jsonCodec.toJson(candidate);
            if (json.length() <= maxChars) {
                return json;
            }
        }
        //最简形态仍超限时保留结构并记录日志
        String json = jsonCodec.toJson(minimal(full));
        log.warn("工具结果超过字符上限，name={}，length={}", full.name(), json.length());
        return json;
    }

    /**
     * 渲染一条不带数值的提示结果。
     *
     * @param name 结果名称
     * @param note 提示文案
     * @return 合法 JSON 字符串
     */
    public String renderNote(String name, String note) {
        return jsonCodec.toJson(new ToolResult(name, null, null, List.of(), note));
    }

    /**
     * 渲染调用次数用尽的提示。
     *
     * @return 合法 JSON 字符串
     */
    public String renderLimitReached() {
        return renderNote(LIMIT_RESULT, "本视角工具调用次数已用尽，请基于现有数据作答");
    }

    /**
     * 生成由完整到极简的候选结果序列。
     *
     * @param full 完整结果
     * @return 候选结果列表
     */
    private List<ToolResult> candidates(ToolResult full) {
        List<ToolResult> candidates = new ArrayList<>();
        //L0 原样
        candidates.add(full);
        //L1 去掉期间并收缩来源
        ToolResult shortSource = new ToolResult(full.name(), shortSource(full.source()), null, full.values(), full.note());
        candidates.add(shortSource);
        //L2 只保留前两个指标
        ToolResult twoValues = new ToolResult(shortSource.name(), shortSource.source(), null,
                limitValues(shortSource.values(), KEEP_VALUES), full.note());
        candidates.add(twoValues);
        //L3 指标名称截短
        candidates.add(new ToolResult(twoValues.name(), twoValues.source(), null,
                shortLabels(twoValues.values()), full.note()));
        //L4 只保留一个指标并注明精简
        candidates.add(minimal(full));
        return candidates;
    }

    /**
     * 生成最简结果。
     *
     * @param full 完整结果
     * @return 只含一个指标的结果
     */
    private ToolResult minimal(ToolResult full) {
        List<ToolValue> values = limitValues(full.values(), 1);
        return new ToolResult(full.name(), shortSource(full.source()), null, shortLabels(values), SLIM_NOTE);
    }

    /**
     * 把来源收缩为代码加末尾段，如 600519.annual.2024 收缩为 600519.2024。
     *
     * @param source 原始来源
     * @return 收缩后的来源
     */
    private String shortSource(String source) {
        if (StringUtils.isBlank(source)) {
            return source;
        }
        String[] parts = source.split("\\.");
        if (parts.length <= 2) {
            return source;
        }
        return parts[0] + "." + parts[parts.length - 1];
    }

    /**
     * 截取前若干个指标。
     *
     * @param values 指标列表
     * @param limit  保留个数
     * @return 截取后的指标列表
     */
    private List<ToolValue> limitValues(List<ToolValue> values, int limit) {
        if (values.size() <= limit) {
            return values;
        }
        return values.subList(0, limit);
    }

    /**
     * 截短指标名称。
     *
     * @param values 指标列表
     * @return 截短名称后的指标列表
     */
    private List<ToolValue> shortLabels(List<ToolValue> values) {
        return values.stream()
                .map(value -> new ToolValue(StringUtils.abbreviate(value.label(), LABEL_MAX_LENGTH),
                        value.value(), value.unit()))
                .toList();
    }
}
