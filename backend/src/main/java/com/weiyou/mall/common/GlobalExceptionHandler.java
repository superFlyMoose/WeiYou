package com.weiyou.mall.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

/**
 * 全局异常处理，把各类异常统一转成 Result 返回。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 业务异常，原样透传业务码和提示 */
    @ExceptionHandler(BizException.class)
    public Result<Void> handleBizException(BizException e) {
        return Result.error(e.getCode(), e.getMessage());
    }

    /**
     * 方法级鉴权（@PreAuthorize）不通过时抛 AccessDeniedException，这里返回 403 + 1006。
     */
    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Result<Void> handleAccessDenied(AccessDeniedException e) {
        return Result.error(ResultCode.PERMISSION_DENIED.getCode(), ResultCode.PERMISSION_DENIED.getMsg());
    }

    /**
     * 参数校验失败（@Valid / @Validated），拼接所有字段错误后返回 400 参数错误码，前端可按字段提示。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidation(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return Result.error(ResultCode.PARAM_ERROR.getCode(), msg);
    }

    /**
     * 缺少必填参数、参数类型不匹配、请求体 JSON 格式错误。
     *
     * 这些都是客户端传参问题，单独返回 400，否则会落到下面的兜底分支变成 500。
     */
    @ExceptionHandler({
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class
    })
    public Result<Void> handleBadRequest(Exception e) {
        log.warn("[param] bad request: {}", e.getMessage());
        return Result.error(ResultCode.PARAM_ERROR.getCode(), "请求参数有误，请检查后重试");
    }

    /** 兜底处理未预料到的异常，日志带 traceId，提示不暴露内部信息 */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        // traceId 由 TraceIdFilter 放进 MDC，logback 里用 %X{traceId} 输出
        log.error("未捕获系统异常:", e);
        // 堆栈和 SQL、路径等内部信息不回给前端
        return Result.error(ResultCode.FAIL.getCode(), "系统繁忙，请稍后再试");
    }
}
