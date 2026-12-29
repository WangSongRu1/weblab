package com.eduadmin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ScheduleRequest {

    @NotNull(message = "课程不能为空")
    private Long courseId;

    @NotNull(message = "星期不能为空")
    @Min(value = 1, message = "星期必须在 1~7")
    @Max(value = 7, message = "星期必须在 1~7")
    private Integer weekday;

    @NotNull(message = "开始节次不能为空")
    @Min(value = 1, message = "开始节次必须在 1~12")
    @Max(value = 12, message = "开始节次必须在 1~12")
    private Integer startSection;

    @NotNull(message = "结束节次不能为空")
    @Min(value = 1, message = "结束节次必须在 1~12")
    @Max(value = 12, message = "结束节次必须在 1~12")
    private Integer endSection;

    @NotBlank(message = "周次范围不能为空")
    private String weekRange;

    @NotBlank(message = "教室不能为空")
    private String classroom;

    /**
     * 可选：不传时按该课程选课学生的班级推导班级冲突。
     */
    private Long classId;
}
