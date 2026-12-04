package com.findebate.agent;

/**
 * 主管输出的结构化部分。
 *
 * @param conclusion 结论，PASS / REJECT / GRAY
 * @param mirrorTest 镜像测试
 * @param keyTension 关键矛盾
 */
public record SupervisorPayload(String conclusion, String mirrorTest, String keyTension) {
}
