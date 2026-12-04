package com.findebate.agent;

import java.util.List;

/**
 * 辩论输出结构。
 *
 * @param args 论据列表
 */
public record DebatePayload(List<String> args) {
}
