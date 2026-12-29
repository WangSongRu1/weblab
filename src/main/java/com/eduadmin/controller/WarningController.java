package com.eduadmin.controller;

import com.eduadmin.common.Result;
import com.eduadmin.dto.WarningItem;
import com.eduadmin.service.WarningService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 路径位于 /api/students/warnings，但业务归属 B2；B1 的 /api/students/{id}
 * 需要用字面量优先的 Spring 路由，确保 warnings 不会被当成 id 解析。
 */
@RestController
@RequestMapping("/api/students")
@RequiredArgsConstructor
public class WarningController {

    private final WarningService warningService;

    @GetMapping("/warnings")
    public Result<List<WarningItem>> warnings() {
        return Result.ok(warningService.listWarnings());
    }
}
