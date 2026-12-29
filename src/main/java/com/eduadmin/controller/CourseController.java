package com.eduadmin.controller;

import com.eduadmin.common.PageResult;
import com.eduadmin.common.Result;
import com.eduadmin.config.RequireRole;
import com.eduadmin.entity.Course;
import com.eduadmin.service.CourseService;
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
 * 课程管理接口 [B1]
 * GET    /api/courses?page=&size=&keyword=&category=   分页 + 模糊查询 + 分类过滤
 * POST   /api/courses                        新增
 * PUT    /api/courses/{id}                   修改
 * DELETE /api/courses/{id}                   删除（有选课或排课记录时拒绝）
 */
@RestController
@RequestMapping("/api/courses")
@RequiredArgsConstructor
public class CourseController {

    private final CourseService courseService;

    @GetMapping
    public Result<PageResult<Course>> page(@RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "10") long size,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) String category) {
        return Result.ok(courseService.page(page, size, keyword, category));
    }

    @PostMapping
    @RequireRole("ADMIN")
    public Result<Course> create(@Valid @RequestBody Course course) {
        return Result.ok("新增成功", courseService.create(course));
    }

    @PutMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Course> update(@PathVariable Long id, @Valid @RequestBody Course course) {
        return Result.ok("修改成功", courseService.update(id, course));
    }

    @DeleteMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Void> delete(@PathVariable Long id) {
        courseService.delete(id);
        return Result.ok("删除成功", null);
    }
}
