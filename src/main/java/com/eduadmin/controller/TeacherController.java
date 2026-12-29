package com.eduadmin.controller;

import com.eduadmin.common.PageResult;
import com.eduadmin.common.Result;
import com.eduadmin.config.RequireRole;
import com.eduadmin.entity.Teacher;
import com.eduadmin.service.TeacherService;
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

/**
 * 教师管理接口 [B1]
 * GET    /api/teachers?page=&size=&keyword=   分页 + 模糊查询
 * POST   /api/teachers                        新增
 * PUT    /api/teachers/{id}                   修改
 * DELETE /api/teachers/{id}                   删除（承担课程或担任班主任时拒绝）
 */
@RestController
@RequestMapping("/api/teachers")
@RequiredArgsConstructor
public class TeacherController {

    private final TeacherService teacherService;

    @GetMapping
    public Result<PageResult<Teacher>> page(@RequestParam(defaultValue = "1") long page,
                                            @RequestParam(defaultValue = "10") long size,
                                            @RequestParam(required = false) String keyword) {
        return Result.ok(teacherService.page(page, size, keyword));
    }

    @PostMapping
    @RequireRole("ADMIN")
    public Result<Teacher> create(@Valid @RequestBody Teacher teacher) {
        return Result.ok("新增成功", teacherService.create(teacher));
    }

    @PutMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Teacher> update(@PathVariable Long id, @Valid @RequestBody Teacher teacher) {
        return Result.ok("修改成功", teacherService.update(id, teacher));
    }

    @DeleteMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Void> delete(@PathVariable Long id) {
        teacherService.delete(id);
        return Result.ok("删除成功", null);
    }
}
