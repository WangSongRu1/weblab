package com.eduadmin.common;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理器：所有异常统一转成 Result{code, message, data}
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiException.class)
    public Result<Object> handleApiException(ApiException e) {
        return Result.fail(e.getCode(), e.getMessage(), e.getData());
    }

    /** @Valid 校验失败（MethodArgumentNotValidException 继承自 BindException） */
    @ExceptionHandler(BindException.class)
    public Result<Object> handleBindException(BindException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .findFirst()
                .orElse("参数错误");
        return Result.fail(400, message);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Object> handleConstraintViolation(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
                .map(v -> v.getMessage())
                .findFirst()
                .orElse("参数错误");
        return Result.fail(400, message);
    }

    @ExceptionHandler({
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class
    })
    public Result<Object> handleBadRequest(Exception e) {
        return Result.fail(400, "参数错误");
    }

    /** 访问不存在的接口或静态资源，返回 404 而不是 500 */
    @ExceptionHandler(NoResourceFoundException.class)
    public Result<Object> handleNoResource(NoResourceFoundException e) {
        return Result.fail(404, "接口或资源不存在：" + e.getResourcePath());
    }

    @ExceptionHandler(Exception.class)
    public Result<Object> handleException(Exception e) {
        log.error("服务器异常", e);
        return Result.fail(500, "服务器异常");
    }
}
