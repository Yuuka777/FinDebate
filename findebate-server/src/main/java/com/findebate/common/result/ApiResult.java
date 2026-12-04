package com.findebate.common.result;

import com.findebate.common.constant.TraceConstants;
import com.findebate.common.enums.ErrorCode;
import org.slf4j.MDC;

/**
 * 统一响应结构。
 *
 * @param code    业务码，取值来自错误码枚举
 * @param message 提示信息
 * @param data    业务数据
 * @param traceId 链路追踪号
 * @param <T>     业务数据类型
 */
public record ApiResult<T>(String code, String message, T data, String traceId) {

    /**
     * 构造成功响应。
     *
     * @param data 业务数据
     * @param <T>  业务数据类型
     * @return 成功响应
     */
    public static <T> ApiResult<T> success(T data) {
        return new ApiResult<>(ErrorCode.SUCCESS.name(), ErrorCode.SUCCESS.getMessage(), data, currentTraceId());
    }

    /**
     * 构造失败响应，提示信息取错误码自带文案。
     *
     * @param errorCode 错误码
     * @return 失败响应
     */
    public static ApiResult<Void> failure(ErrorCode errorCode) {
        return new ApiResult<>(errorCode.name(), errorCode.getMessage(), null, currentTraceId());
    }

    /**
     * 构造失败响应，提示信息由调用方指定。
     *
     * @param errorCode 错误码
     * @param message   提示信息
     * @return 失败响应
     */
    public static ApiResult<Void> failure(ErrorCode errorCode, String message) {
        return new ApiResult<>(errorCode.name(), message, null, currentTraceId());
    }

    /**
     * 读取当前请求的追踪号。
     *
     * @return 追踪号，不在请求线程中时为 null
     */
    private static String currentTraceId() {
        return MDC.get(TraceConstants.TRACE_ID);
    }
}
