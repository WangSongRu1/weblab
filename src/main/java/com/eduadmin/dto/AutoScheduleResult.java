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
