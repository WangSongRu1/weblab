package com.eduadmin.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 读取 B1 AuthInterceptor 写入 request 的登录用户信息。
 *
 * <p>B1 的约定是 request attribute：userId、username、role、refId。
 * B2 只读这些 attribute，不依赖 B1 的 JWT 解析实现。</p>
 */
public final class UserContext {

    private UserContext() {
    }

    public static CurrentUser require() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) {
            throw new ApiException(401, "未登录或登录已过期");
        }
        HttpServletRequest request = servletAttributes.getRequest();
        Object userId = request.getAttribute("userId");
        String role = (String) request.getAttribute("role");
        if (userId == null || role == null) {
            throw new ApiException(401, "未登录或登录已过期");
        }
        Object refId = request.getAttribute("refId");
        return new CurrentUser(
                ((Number) userId).longValue(),
                refId == null ? null : ((Number) refId).longValue(),
                (String) request.getAttribute("username"),
                role,
                null
        );
    }
}
