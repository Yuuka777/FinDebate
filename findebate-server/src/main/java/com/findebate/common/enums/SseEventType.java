package com.findebate.common.enums;

import lombok.Getter;

/**
 * SSE 事件类型，code 即事件名。
 */
@Getter
public enum SseEventType {

    /**
     * 阶段切换
     */
    STAGE("stage"),

    /**
     * 单个视角完成
     */
    PERSPECTIVE_DONE("perspective_done"),

    /**
     * 辩论开始
     */
    DEBATE_START("debate_start"),

    /**
     * 单方论据产出
     */
    DEBATE_ARGS("debate_args"),

    /**
     * 报告正文增量
     */
    DELTA("delta"),

    /**
     * 结构化报告下发
     */
    REPORT("report"),

    /**
     * 对话正文增量
     */
    CHAT_DELTA("chat_delta"),

    /**
     * 对话本条结束
     */
    CHAT_DONE("chat_done"),

    /**
     * 任务结束
     */
    DONE("done"),

    /**
     * 任务失败
     */
    ERROR("error");

    /**
     * 事件名，前端按此分发
     */
    private final String code;

    /**
     * 构造事件类型。
     *
     * @param code 事件名
     */
    SseEventType(String code) {
        this.code = code;
    }
}
