package com.eduadmin.controller;

import com.eduadmin.common.Result;
import com.eduadmin.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口 [B1]
 * POST /api/auth/login  登录（唯一放行、无需 Token 的接口）
 * GET  /api/auth/me     当前登录用户
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Result<AuthService.LoginResponse> login(@Valid @RequestBody AuthService.LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    @GetMapping("/me")
    public Result<AuthService.CurrentUser> me(@RequestAttribute("userId") Long userId) {
        return Result.ok(authService.me(userId));
    }
}
