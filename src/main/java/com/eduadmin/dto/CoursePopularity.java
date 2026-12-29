package com.eduadmin.dto;

import lombok.Data;

/**
 * 前端 dashboard.js 需要 {name, count}，count 表示该课程选课人数。
 */
@Data
public class CoursePopularity {

    private String name;
    private Long count;
}
