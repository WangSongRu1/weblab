package com.eduadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AutoScheduleResult {

    private List<Assigned> assigned = new ArrayList<>();
    private List<Failed> failed = new ArrayList<>();
    private List<AutoConflict> conflicts = new ArrayList<>();
    /** 算法标识：加权评分贪心（V2） */
    private String algorithm = "WEIGHTED_GREEDY_V2";
    /** 已排条目的平均评分，用于展示排课质量 */
    private Double avgScore;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Assigned {
        private Long scheduleId;
        private Long courseId;
        private String courseName;
        private Integer weekday;
        private Integer startSection;
        private Integer endSection;
        private String weekRange;
        private String classroom;
        /** 该条排课的加权评分，越高越理想 */
        private Integer score;
        /** 为什么排在这里：命中的评分因子 */
        private String reason;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Failed {
        private Long courseId;
        private String courseName;
        private String reason;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AutoConflict {
        private String course;
        private Long courseId;
        private String type;
        private Long scheduleId;
        private String message;
    }
}
