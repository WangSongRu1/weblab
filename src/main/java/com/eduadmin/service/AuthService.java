package com.eduadmin.service;

import jakarta.validation.constraints.NotBlank;

public interface AuthService {

    /** 登录请求体 */
    record LoginRequest(
            @NotBlank(message = "用户名不能为空") String username,
            @NotBlank(message = "密码不能为空") String password) {
    }

    /** 登录响应：与前端 auth.js 期望字段一致 */
    record LoginResponse(String token, String role, String realName, Long userId, Long refId) {
    }

    /** 当前登录用户信息 */
    record CurrentUser(Long id, String username, String role, String realName, Long refId) {
    }

    LoginResponse login(LoginRequest request);

    CurrentUser me(Long userId);
}
