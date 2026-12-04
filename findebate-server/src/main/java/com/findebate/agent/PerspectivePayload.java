package com.findebate.agent;

import java.math.BigDecimal;
import java.util.List;

/**
 * 模型返回的视角结果。
 *
 * @param score     评分，1.0-5.0
 * @param claim     一句话主张，不超过 40 字
 * @param arguments 论据列表
 * @param blindSpot 最大盲点
 */
public record PerspectivePayload(BigDecimal score, String claim, List<String> arguments, String blindSpot) {
}
