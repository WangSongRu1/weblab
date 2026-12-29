package com.eduadmin.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 对应 warning.js 的字段：studentId/studentNo/name/className/gpa/failCount/
 * failCourses/reason/level/warn。
 */
@Data
public class WarningItem {

    private Long studentId;
    private String studentNo;
    private String name;
    private String className;
    private BigDecimal gpa;
    private int failCount;
    private List<String> failCourses;
    private String reason;
    private String level;
    private boolean warn;
}
