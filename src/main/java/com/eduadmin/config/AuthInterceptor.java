package com.eduadmin.config;

import com.eduadmin.common.JwtUtil;
import com.eduadmin.common.Result;
import com.eduadmin.entity.User;
import com.eduadmin.mapper.UserMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * 登录拦截器 [B1]
 * 1. 校验 Authorization: Bearer <token>，通过后把 userId / username / role / refId 写入 request 属性
 * 2. 校验 @RequireRole 角色权限注解（方法优先于类），不满足返回 403
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;
    private final UserMapper userMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, Result.fail(401, "未登录或登录已过期"));
            return false;
        }
        Claims claims;
        try {
            claims = jwtUtil.parseToken(header.substring(7).trim());
        } catch (Exception e) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, Result.fail(401, "未登录或登录已过期"));
            return false;
        }
        Long userId = Long.valueOf(claims.getSubject());
        User account = userMapper.selectById(userId);
        if (account == null || !"ACTIVE".equals(account.getStatus())) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, Result.fail(401, "账号已禁用或不存在，请重新登录"));
            return false;
        }
        String role = account.getRole();
        request.setAttribute("userId", userId);
        request.setAttribute("username", claims.get("username", String.class));
        request.setAttribute("role", role);
        Object refId = claims.get("refId");
        request.setAttribute("refId", refId == null ? null : ((Number) refId).longValue());

        if (handler instanceof HandlerMethod method) {
            RequireRole requireRole = method.getMethodAnnotation(RequireRole.class);
            if (requireRole == null) {
                requireRole = method.getBeanType().getAnnotation(RequireRole.class);
            }
            if (requireRole != null && (role == null || Arrays.stream(requireRole.value()).noneMatch(r -> r.equals(role)))) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN, Result.fail(403, "无权限"));
                return false;
            }
        }
        return true;
    }

    private void writeError(HttpServletResponse response, int status, Result<?> body) throws Exception {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
