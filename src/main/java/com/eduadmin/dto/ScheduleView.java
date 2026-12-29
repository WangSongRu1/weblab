package com.eduadmin.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 课表展示对象（对应前端 schedule.js / mock.js 的 scheduleView）。
 */
@Data
public class ScheduleView {

    private Long id;
    private Long courseId;
    private Integer weekday;
    private Integer startSection;
    private Integer endSection;
    private String weekRange;
    private String classroom;
    private String courseName;
    private String courseCode;
    private String category;
    private BigDecimal credits;
    private Long teacherId;
    private String teacherName;
}
