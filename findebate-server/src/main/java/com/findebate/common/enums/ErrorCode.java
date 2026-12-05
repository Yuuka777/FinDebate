package com.findebate.common.enums;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 业务错误码，枚举名即响应体中的 code。
 */
@Getter
public enum ErrorCode {

    /**
     * 请求成功
     */
    SUCCESS("成功", HttpStatus.OK),

    /**
     * 请求参数校验失败
     */
    PARAM_INVALID("请求参数不合法", HttpStatus.BAD_REQUEST),

    /**
     * 数据源未收录该公司
     */
    COMPANY_NOT_SUPPORTED("数据源未收录该公司", HttpStatus.BAD_REQUEST),

    /**
     * 任务不存在
     */
    TASK_NOT_FOUND("任务不存在", HttpStatus.NOT_FOUND),

    /**
     * 任务尚未完成
     */
    TASK_NOT_COMPLETED("任务尚未完成", HttpStatus.CONFLICT),

    /**
     * 任务正在执行中
     */
    TASK_ALREADY_RUNNING("任务正在执行中", HttpStatus.CONFLICT),

    /**
     * 任务已完成
     */
    TASK_ALREADY_COMPLETED("任务已完成", HttpStatus.CONFLICT),

    /**
     * 任务队列已满
     */
    TASK_REJECTED("任务队列已满", HttpStatus.TOO_MANY_REQUESTS),

    /**
     * 任务执行超时
     */
    TASK_TIMEOUT("任务执行超时", HttpStatus.INTERNAL_SERVER_ERROR),

    /**
     * 财报数据缺失
     */
    DATA_SOURCE_MISSING("财报数据缺失", HttpStatus.INTERNAL_SERVER_ERROR),

    /**
     * 模型调用失败
     */
    LLM_CALL_FAILED("模型调用失败", HttpStatus.INTERNAL_SERVER_ERROR),

    /**
     * Token 预算耗尽
     */
    BUDGET_EXCEEDED("Token 预算耗尽", HttpStatus.INTERNAL_SERVER_ERROR),

    /**
     * 对话会话额度不足或并发提交
     */
    CHAT_LIMIT_EXCEEDED("对话额度已用完或正在回答", HttpStatus.BAD_REQUEST),

    /**
     * 报告数值与工具结果不一致
     */
    NUMERIC_MISMATCH("报告数值与工具结果不一致", HttpStatus.INTERNAL_SERVER_ERROR),

    /**
     * 模型输出解析失败
     */
    JSON_PARSE_FAILED("模型输出解析失败", HttpStatus.INTERNAL_SERVER_ERROR),

    /**
     * 服务重启导致任务中断
     */
    SERVER_RESTART("服务重启导致任务中断", HttpStatus.INTERNAL_SERVER_ERROR),

    /**
     * 系统内部错误
     */
    INTERNAL_ERROR("系统内部错误", HttpStatus.INTERNAL_SERVER_ERROR);

    /**
     * 返回给调用方的提示信息
     */
    private final String message;

    /**
     * 对应的 HTTP 状态码
     */
    private final HttpStatus httpStatus;

    /**
     * 构造错误码。
     *
     * @param message    提示信息
     * @param httpStatus HTTP 状态码
     */
    ErrorCode(String message, HttpStatus httpStatus) {
        this.message = message;
        this.httpStatus = httpStatus;
    }
}
