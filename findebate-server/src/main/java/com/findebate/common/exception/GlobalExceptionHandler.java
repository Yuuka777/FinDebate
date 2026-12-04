package com.findebate.common.exception;

import com.findebate.common.enums.ErrorCode;
import com.findebate.common.result.ApiResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * 全局异常处理，把异常转换为统一响应结构。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 处理业务异常，HTTP 状态取错误码定义的取值。
     *
     * @param e 业务异常
     * @return 统一响应
     */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResult<Void>> handleBizException(BizException e) {
        //记录业务异常，业务失败不打堆栈
        log.warn("业务异常，code={}，message={}", e.getErrorCode().name(), e.getMessage());
        //按错误码的 HTTP 状态返回
        return ResponseEntity.status(e.getErrorCode().getHttpStatus())
                .body(ApiResult.failure(e.getErrorCode(), e.getMessage()));
    }

    /**
     * 处理请求体参数校验失败。
     *
     * @param e 参数校验异常
     * @return 统一响应
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResult<Void>> handleValidationException(MethodArgumentNotValidException e) {
        //拼接字段级错误信息
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("；"));
        //记录校验失败原因
        log.warn("参数校验失败，message={}", message);
        //返回参数错误
        return ResponseEntity.status(ErrorCode.PARAM_INVALID.getHttpStatus())
                .body(ApiResult.failure(ErrorCode.PARAM_INVALID, message));
    }

    /**
     * 处理请求体无法解析。
     *
     * @param e 解析异常
     * @return 统一响应
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResult<Void>> handleUnreadable(HttpMessageNotReadableException e) {
        //记录解析失败，不打印请求体内容
        log.warn("请求体解析失败，reason={}", e.getMessage());
        //按参数错误返回
        return ResponseEntity.status(ErrorCode.PARAM_INVALID.getHttpStatus())
                .body(ApiResult.failure(ErrorCode.PARAM_INVALID, "请求体格式不正确"));
    }

    /**
     * 处理路径参数类型不匹配。
     *
     * @param e 类型转换异常
     * @return 统一响应
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResult<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        //记录非法参数
        log.warn("参数类型不匹配，name={}，value={}", e.getName(), e.getValue());
        //返回参数错误
        return ResponseEntity.status(ErrorCode.PARAM_INVALID.getHttpStatus())
                .body(ApiResult.failure(ErrorCode.PARAM_INVALID, "参数不合法：" + e.getName()));
    }

    /**
     * 处理未预期的异常。
     *
     * @param e 异常
     * @return 统一响应
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResult<Void>> handleException(Exception e) {
        //记录完整堆栈用于排查
        log.error("系统内部错误", e);
        //对外只返回统一错误码
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResult.failure(ErrorCode.INTERNAL_ERROR));
    }
}
