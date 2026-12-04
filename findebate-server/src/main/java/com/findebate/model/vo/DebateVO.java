package com.findebate.model.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 辩论结果出参。
 *
 * @param triggered     是否触发
 * @param triggerReason 触发原因
 * @param focus         争议焦点
 * @param bullName      多方对应视角
 * @param bullScore     多方评分
 * @param bullArgs      多方论据
 * @param bearName      空方对应视角
 * @param bearScore     空方评分
 * @param bearArgs      空方论据
 * @param tokenUsed     辩论消耗 Token
 */
public record DebateVO(boolean triggered, String triggerReason, String focus,
                       String bullName, BigDecimal bullScore, List<String> bullArgs,
                       String bearName, BigDecimal bearScore, List<String> bearArgs, int tokenUsed) {
}
