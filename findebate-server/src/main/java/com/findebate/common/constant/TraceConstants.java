package com.findebate.common.constant;

/**
 * 链路追踪相关常量。
 */
public final class TraceConstants {

    /**
     * 日志与响应中使用的追踪号键名
     */
    public static final String TRACE_ID = "traceId";

    /**
     * 响应头中的追踪号名称
     */
    public static final String TRACE_HEADER = "X-Trace-Id";

    /**
     * 私有构造方法，常量类只提供静态字段。
     */
    private TraceConstants() {
    }
}
