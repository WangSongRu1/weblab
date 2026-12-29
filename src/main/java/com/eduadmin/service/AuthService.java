package com.eduadmin.service;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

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

    /** 修改密码请求体 */
    record ChangePasswordRequest(
            @NotBlank(message = "当前密码不能为空") String oldPassword,
            @NotBlank(message = "新密码不能为空")
            @Size(min = 8, max = 64, message = "新密码长度需为 8~64 位") String newPassword) {
    }

    LoginResponse login(LoginRequest request);

    CurrentUser me(Long userId);

    /** 用当前有效 Token 换取新 Token（滑动续期，避免长时间操作中途掉线） */
    LoginResponse refresh(Long userId);

    /** 修改本人密码：校验原密码 + 复杂度（至少 8 位且同时含字母和数字） */
    void changePassword(Long userId, ChangePasswordRequest request);
}
