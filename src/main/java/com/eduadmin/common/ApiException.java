package com.eduadmin.common;

import lombok.Getter;

/**
 * 业务异常：由 GlobalExceptionHandler 统一转换为 Result
 */
@Getter
public class ApiException extends RuntimeException {

    private final int code;
    private final Object data;

    public ApiException(String message) {
        this(400, message, null);
    }

    public ApiException(int code, String message) {
        this(code, message, null);
    }

    public ApiException(int code, String message, Object data) {
        super(message);
        this.code = code;
        this.data = data;
    }
}
