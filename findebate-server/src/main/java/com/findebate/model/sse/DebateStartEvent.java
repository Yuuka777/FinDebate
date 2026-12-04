package com.findebate.model.sse;

import java.math.BigDecimal;

/**
 * 辩论开始事件。
 *
 * @param taskId    任务主键
 * @param focus     争议焦点
 * @param bullName  多方对应视角
 * @param bullScore 多方评分
 * @param bearName  空方对应视角
 * @param bearScore 空方评分
 */
public record DebateStartEvent(Long taskId, String focus, String bullName, BigDecimal bullScore,
                               String bearName, BigDecimal bearScore) {
}
