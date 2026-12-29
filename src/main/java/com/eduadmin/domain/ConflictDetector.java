package com.eduadmin.domain;

import com.eduadmin.dto.Conflict;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 纯算法：教师 / 班级 / 教室三重冲突检测，不依赖 Spring 或数据库，便于单元测试。
 * 判定维度：同星期 + 节次区间重叠 + 周次区间重叠。
 */
public final class ConflictDetector {

    private static final String[] WEEKDAYS = {"一", "二", "三", "四", "五", "六", "日"};

    private ConflictDetector() {
    }

    /**
     * @param classes 该课涉及的行政班，key=classId，value=班级名（用于可读提示）
     */
    public record Slot(
            Long scheduleId,
            Long courseId,
            String courseName,
            Long teacherId,
            String teacherName,
            Map<Long, String> classes,
            int weekday,
            int startSection,
            int endSection,
            String weekRange,
            String classroom
    ) {
        public Slot {
            classes = classes == null ? Map.of() : Map.copyOf(classes);
        }
    }

    public static List<Conflict> detect(Slot candidate, Collection<Slot> existing) {
        List<Conflict> conflicts = new ArrayList<>();
        if (candidate == null || existing == null) {
            return conflicts;
        }
        WeekRange candidateWeeks = WeekRange.parse(candidate.weekRange());
        for (Slot other : existing) {
            if (other == null || other.scheduleId() == null) {
                continue;
            }
            if (Objects.equals(candidate.scheduleId(), other.scheduleId())) {
                continue;
            }
            if (candidate.weekday() != other.weekday()) {
                continue;
            }
            if (!sectionsOverlap(candidate.startSection(), candidate.endSection(),
                    other.startSection(), other.endSection())) {
                continue;
            }
            if (!candidateWeeks.overlaps(WeekRange.parse(other.weekRange()))) {
                continue;
            }

            String when = "周" + weekdayName(candidate.weekday())
                    + "第" + candidate.startSection() + "-" + candidate.endSection() + "节"
                    + "（" + other.weekRange() + "周）";

            if (candidate.teacherId() != null && Objects.equals(candidate.teacherId(), other.teacherId())) {
                String teacher = candidate.teacherName() != null ? candidate.teacherName()
                        : (other.teacherName() != null ? other.teacherName() : "教师");
                conflicts.add(new Conflict("TEACHER", other.scheduleId(),
                        "教师「" + teacher + "」在" + when + "已有「" + other.courseName() + "」"));
            }

            List<String> sharedClassNames = sharedClassNames(candidate.classes(), other.classes());
            if (!sharedClassNames.isEmpty()) {
                conflicts.add(new Conflict("CLASS", other.scheduleId(),
                        "班级「" + String.join("、", sharedClassNames) + "」在" + when
                                + "已有「" + other.courseName() + "」"));
            }

            if (candidate.classroom() != null && !candidate.classroom().isBlank()
                    && candidate.classroom().equals(other.classroom())) {
                conflicts.add(new Conflict("CLASSROOM", other.scheduleId(),
                        "教室「" + candidate.classroom() + "」在" + when
                                + "已被「" + other.courseName() + "」占用"));
            }
        }
        return conflicts;
    }

    private static List<String> sharedClassNames(Map<Long, String> left, Map<Long, String> right) {
        if (left.isEmpty() || right.isEmpty()) {
            return List.of();
        }
        Map<Long, String> shared = new LinkedHashMap<>();
        for (Map.Entry<Long, String> entry : left.entrySet()) {
            if (right.containsKey(entry.getKey())) {
                shared.put(entry.getKey(), entry.getValue() == null ? ("班级#" + entry.getKey()) : entry.getValue());
            }
        }
        return new ArrayList<>(shared.values());
    }

    public static boolean sectionsOverlap(int aStart, int aEnd, int bStart, int bEnd) {
        return aStart <= bEnd && bStart <= aEnd;
    }

    public static String weekdayName(int weekday) {
        if (weekday < 1 || weekday > 7) {
            return String.valueOf(weekday);
        }
        return WEEKDAYS[weekday - 1];
    }
}
