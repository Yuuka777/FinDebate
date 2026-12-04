package com.findebate.model.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 单视角分析出参。
 *
 * @param perspective 视角代码
 * @param name        视角中文名
 * @param score       评分
 * @param claim       一句话主张
 * @param arguments   论据列表
 * @param blindSpot   最大盲点
 * @param tokenUsed   本次消耗 Token
 * @param elapsedMs   本次耗时（毫秒）
 */
public record PerspectiveVO(String perspective, String name, BigDecimal score, String claim,
                            List<String> arguments, String blindSpot, int tokenUsed, long elapsedMs) {
}
