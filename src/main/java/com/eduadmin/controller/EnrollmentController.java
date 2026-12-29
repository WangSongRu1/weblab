package com.eduadmin.controller;

import com.eduadmin.common.PageResult;
import com.eduadmin.common.Result;
import com.eduadmin.common.UserContext;
import com.eduadmin.config.RequireRole;
import com.eduadmin.dto.EnrollmentCreateRequest;
import com.eduadmin.dto.EnrollmentView;
import com.eduadmin.dto.ScoreUpdateRequest;
import com.eduadmin.service.EnrollmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/enrollments")
@RequiredArgsConstructor
public class EnrollmentController {

    private final EnrollmentService enrollmentService;

    @GetMapping
    public Result<PageResult<EnrollmentView>> page(
            @RequestParam(required = false) Long studentId,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(enrollmentService.page(
                studentId, courseId, keyword, status, page, size, UserContext.require()));
    }

    @PostMapping
    @RequireRole({"ADMIN", "STUDENT"})
    public Result<EnrollmentView> enroll(@Valid @RequestBody EnrollmentCreateRequest request) {
        return Result.ok("选课成功", enrollmentService.enroll(request, UserContext.require()));
    }

    @DeleteMapping("/{id}")
    @RequireRole({"ADMIN", "STUDENT"})
    public Result<Void> drop(@PathVariable Long id) {
        enrollmentService.drop(id, UserContext.require());
        return Result.ok("退选成功", null);
    }

    @PutMapping("/{id}/score")
    @RequireRole({"ADMIN", "TEACHER"})
    public Result<EnrollmentView> updateScore(@PathVariable Long id,
                                              @RequestBody ScoreUpdateRequest request) {
        EnrollmentView view = enrollmentService.updateScore(id, request, UserContext.require());
        return Result.ok(view.getScore() == null ? "成绩已清空" : "成绩已保存", view);
    }
}
