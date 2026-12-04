package com.findebate.model.sse;

import java.util.List;

/**
 * 单方辩论论据事件，用量只在辩论整体结束后汇总。
 *
 * @param taskId 任务主键
 * @param side   辩论立场
 * @param name   对应视角名称
 * @param args   论据列表
 */
public record DebateArgsEvent(Long taskId, String side, String name, List<String> args) {
}
