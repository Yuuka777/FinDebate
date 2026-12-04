package com.findebate.model.sse;

import java.math.BigDecimal;
import java.util.List;

/**
 * 单视角完成事件，失败时 score 为空并带 note。
 *
 * @param taskId      任务主键
 * @param perspective 视角代码
 * @param name        视角中文名
 * @param score       评分
 * @param claim       一句话主张
 * @param arguments   论据列表
 * @param blindSpot   最大盲点
 * @param tokenUsed   该视角消耗 Token
 * @param elapsedMs   该视角耗时
 * @param failed      是否失败
 * @param note        失败原因
 */
public record PerspectiveDoneEvent(Long taskId, String perspective, String name, BigDecimal score, String claim,
                                   List<String> arguments, String blindSpot, int tokenUsed, long elapsedMs,
                                   boolean failed, String note) {
}
