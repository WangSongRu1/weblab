package com.eduadmin.controller;

import com.eduadmin.common.PageResult;
import com.eduadmin.common.Result;
import com.eduadmin.config.RequireRole;
import com.eduadmin.entity.ClassInfo;
import com.eduadmin.service.ClassInfoService;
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
 * 班级管理接口 [B1]
 * GET    /api/classes?page=&size=&keyword=   分页 + 模糊查询
 * POST   /api/classes                        新增
 * PUT    /api/classes/{id}                   修改
 * DELETE /api/classes/{id}                   删除（班级下仍有学生时拒绝）
 */
@RestController
@RequestMapping("/api/classes")
@RequiredArgsConstructor
public class ClassController {

    private final ClassInfoService classInfoService;

    @GetMapping
    public Result<PageResult<ClassInfo>> page(@RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "10") long size,
                                              @RequestParam(required = false) String keyword) {
        return Result.ok(classInfoService.page(page, size, keyword));
    }

    @PostMapping
    @RequireRole("ADMIN")
    public Result<ClassInfo> create(@Valid @RequestBody ClassInfo classInfo) {
        return Result.ok("新增成功", classInfoService.create(classInfo));
    }

    @PutMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<ClassInfo> update(@PathVariable Long id, @Valid @RequestBody ClassInfo classInfo) {
        return Result.ok("修改成功", classInfoService.update(id, classInfo));
    }

    @DeleteMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Void> delete(@PathVariable Long id) {
        classInfoService.delete(id);
        return Result.ok("删除成功", null);
    }
}
