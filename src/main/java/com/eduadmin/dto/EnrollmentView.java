package com.eduadmin.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 选课记录的前端展示对象（对应前端 enrollment.js / mock.js 的 enrollmentView）。
 */
@Data
public class EnrollmentView {

    private Long id;
    private Long studentId;
    private Long courseId;
    private String semester;
    private BigDecimal score;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime enrollTime;
    private String status;
    private String studentName;
    private String studentNo;
    private String courseName;
    private String courseCode;
    private String category;
    private BigDecimal credits;
    private String teacherName;
}
