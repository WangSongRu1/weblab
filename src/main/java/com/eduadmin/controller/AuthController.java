package com.eduadmin.controller;

import com.eduadmin.common.Result;
import com.eduadmin.common.UserContext;
import com.eduadmin.dto.LoginRequest;
import com.eduadmin.dto.LoginResponse;
import com.eduadmin.dto.MeResponse;
import com.eduadmin.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    @GetMapping("/me")
    public Result<MeResponse> me() {
        return Result.ok(authService.me(UserContext.require()));
    }
}
