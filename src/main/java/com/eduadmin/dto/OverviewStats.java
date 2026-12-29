package com.eduadmin.dto;

/**
 * 对应前端 dashboard.js 的看板指标字段名。
 */
public record OverviewStats(
        long studentCount,
        long teacherCount,
        long courseCount,
        long classCount,
        long enrollmentCount,
        long warningCount,
        double avgGpa,
        long openCourseCount
) {
}
