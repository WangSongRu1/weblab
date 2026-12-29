package com.eduadmin.controller;

import com.eduadmin.common.Result;
import com.eduadmin.common.UserContext;
import com.eduadmin.config.RequireRole;
import com.eduadmin.dto.AutoScheduleResult;
import com.eduadmin.dto.ScheduleRequest;
import com.eduadmin.dto.ScheduleView;
import com.eduadmin.service.ScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/schedule")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    @GetMapping
    public Result<List<ScheduleView>> list(
            @RequestParam(required = false) Long studentId,
            @RequestParam(required = false) Long teacherId,
            @RequestParam(required = false) Long courseId) {
        return Result.ok(scheduleService.list(studentId, teacherId, courseId, UserContext.require()));
    }

    @PostMapping
    @RequireRole("ADMIN")
    public Result<ScheduleView> create(@Valid @RequestBody ScheduleRequest request) {
        return Result.ok("排课成功", scheduleService.create(request, UserContext.require()));
    }

    @DeleteMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Void> delete(@PathVariable Long id) {
        scheduleService.delete(id, UserContext.require());
        return Result.ok("已删除", null);
    }

    @PostMapping("/auto")
    @RequireRole("ADMIN")
    public Result<AutoScheduleResult> auto(@RequestParam(defaultValue = "false") boolean clear) {
        AutoScheduleResult result = scheduleService.auto(UserContext.require(), clear);
        String message = result.getAssigned().isEmpty() && result.getFailed().isEmpty()
                ? "所有课程均已有课表"
                : "自动排课完成：成功 " + result.getAssigned().size()
                + " 条，失败 " + result.getFailed().size() + " 门";
        return Result.ok(message, result);
    }
}
