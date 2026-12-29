package com.eduadmin.controller;

import com.eduadmin.common.Result;
import com.eduadmin.common.UserContext;
import com.eduadmin.service.CurriculumService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 培养方案与按方案选课接口
 * GET /api/curriculum/plans?studentId=       各模块学分进度、缺口与待选课程
 * GET /api/curriculum/suggestions?category=  指定分类下按方案推荐的待选课程
 */
@RestController
@RequestMapping("/api/curriculum")
@RequiredArgsConstructor
public class CurriculumController {

    private final CurriculumService curriculumService;

    @GetMapping("/plans")
    public Result<Map<String, Object>> plans(@RequestParam(required = false) Long studentId) {
        return Result.ok(curriculumService.progress(studentId, UserContext.require()));
    }

    @GetMapping("/suggestions")
    public Result<List<Map<String, Object>>> suggestions(@RequestParam String category,
                                                         @RequestParam(required = false) Long studentId) {
        return Result.ok(curriculumService.suggestions(category, studentId, UserContext.require()));
    }
}
