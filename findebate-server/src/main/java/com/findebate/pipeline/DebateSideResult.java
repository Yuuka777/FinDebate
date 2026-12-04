package com.findebate.pipeline;

import com.findebate.common.enums.DebateSide;

import java.math.BigDecimal;
import java.util.List;

/**
 * 单方辩论结果，用量在整体结束后汇总。
 *
 * @param side      辩论立场
 * @param name      对应视角名称
 * @param score     对应视角评分
 * @param args      论据列表
 * @param elapsedMs 该方耗时
 * @param failed    是否失败
 * @param note      失败原因
 */
public record DebateSideResult(DebateSide side, String name, BigDecimal score, List<String> args,
                               long elapsedMs, boolean failed, String note) {
}
