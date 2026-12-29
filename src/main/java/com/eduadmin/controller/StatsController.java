package com.eduadmin.controller;

import com.eduadmin.common.Result;
import com.eduadmin.dto.CoursePopularity;
import com.eduadmin.dto.OverviewStats;
import com.eduadmin.dto.ScoreDistributionItem;
import com.eduadmin.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @GetMapping("/overview")
    public Result<OverviewStats> overview() {
        return Result.ok(statsService.overview());
    }

    @GetMapping("/score-distribution")
    public Result<List<ScoreDistributionItem>> scoreDistribution() {
        return Result.ok(statsService.scoreDistribution());
    }

    /**
     * 当前前端 dashboard.js 还调用了热门课程，策略表未列，但按页面实际调用补齐。
     */
    @GetMapping("/course-popularity")
    public Result<List<CoursePopularity>> coursePopularity() {
        return Result.ok(statsService.coursePopularity());
    }
}
