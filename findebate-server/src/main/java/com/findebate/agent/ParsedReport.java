package com.findebate.agent;

import com.findebate.common.enums.Conclusion;

/**
 * 主管输出解析结果。
 *
 * @param markdown   报告正文，不含尾部 JSON 块
 * @param conclusion 最终结论
 * @param mirrorTest 镜像测试
 * @param keyTension 关键矛盾
 */
public record ParsedReport(String markdown, Conclusion conclusion, String mirrorTest, String keyTension) {
}
