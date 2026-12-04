package com.findebate.common.exception;

import com.findebate.common.enums.ErrorCode;
import lombok.Getter;

/**
 * 业务异常，携带错误码与提示信息。
 */
@Getter
public class BizException extends RuntimeException {

    /**
     * 业务错误码
     */
    private final ErrorCode errorCode;

    /**
     * 使用错误码自带的提示信息构造异常。
     *
     * @param errorCode 业务错误码
     */
    public BizException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    /**
     * 使用自定义提示信息构造异常。
     *
     * @param errorCode 业务错误码
     * @param message   提示信息
     */
    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
}
