package com.eduadmin.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger 文档配置。
 *
 * <p>启动后访问：</p>
 * <ul>
 *   <li>Swagger UI：<a href="http://localhost:8080/swagger-ui.html">/swagger-ui.html</a></li>
 *   <li>OpenAPI JSON：<a href="http://localhost:8080/v3/api-docs">/v3/api-docs</a></li>
 * </ul>
 * <p>统一返回体 {code, message, data}；除 /api/auth/login 外均需在
 * Swagger UI 右上角 Authorize 中填入登录返回的 token。</p>
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI eduAdminOpenAPI() {
        final String scheme = "bearerAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("EduAdmin 智慧教务管理系统 API")
                        .version("1.0.0")
                        .description("基础数据、选课退选、课表排课、成绩统计、学业预警、推荐与学业助手的 REST 接口。"
                                + "统一返回 {code, message, data}；除登录接口外需携带 Authorization: Bearer <token>。")
                        .license(new License().name("课程项目 · 教学演示")))
                .addSecurityItem(new SecurityRequirement().addList(scheme))
                .components(new Components().addSecuritySchemes(scheme,
                        new SecurityScheme()
                                .name(scheme)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("登录 /api/auth/login 获取 token 后填入")));
    }
}
