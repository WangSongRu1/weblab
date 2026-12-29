package com.eduadmin.controller;

import com.eduadmin.common.PageResult;
import com.eduadmin.common.Result;
import com.eduadmin.config.RequireRole;
import com.eduadmin.entity.Student;
import com.eduadmin.service.StudentService;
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
 * 学生管理接口 [B1]
 * GET    /api/students?page=&size=&keyword=   分页 + 模糊查询
 * POST   /api/students                        新增
 * PUT    /api/students/{id}                   修改
 * DELETE /api/students/{id}                   删除（有选课记录时拒绝）
 */
@RestController
@RequestMapping("/api/students")
@RequiredArgsConstructor
public class StudentController {

    private final StudentService studentService;

    @GetMapping
    public Result<PageResult<Student>> page(@RequestParam(defaultValue = "1") long page,
                                            @RequestParam(defaultValue = "10") long size,
                                            @RequestParam(required = false) String keyword) {
        return Result.ok(studentService.page(page, size, keyword));
    }

    @PostMapping
    @RequireRole("ADMIN")
    public Result<Student> create(@Valid @RequestBody Student student) {
        return Result.ok("新增成功", studentService.create(student));
    }

    @PutMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Student> update(@PathVariable Long id, @Valid @RequestBody Student student) {
        return Result.ok("修改成功", studentService.update(id, student));
    }

    @DeleteMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Void> delete(@PathVariable Long id) {
        studentService.delete(id);
        return Result.ok("删除成功", null);
    }
}
