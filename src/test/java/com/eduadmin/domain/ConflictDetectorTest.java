package com.eduadmin.domain;

import com.eduadmin.dto.Conflict;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ConflictDetectorTest {

    private ConflictDetector.Slot slot(Long id, Long courseId, String courseName, Long teacherId,
                                       Map<Long, String> classes, int day, int start, int end,
                                       String weeks, String room) {
        return new ConflictDetector.Slot(id, courseId, courseName, teacherId, "教师" + teacherId,
                classes, day, start, end, weeks, room);
    }

    @Test
    void detectsAllThreeConflictsForOverlappingTime() {
        ConflictDetector.Slot existing = slot(11L, 1L, "数据结构", 1L,
                Map.of(1L, "计算机 2024-1 班"), 1, 1, 2, "1-16", "教 301");
        // 候选与已有记录同星期、节次重叠、周次重叠，同时命中同教师、同班级、同教室。
        ConflictDetector.Slot candidate = slot(null, 99L, "新课程", 1L,
                Map.of(1L, "计算机 2024-1 班", 2L, "另一个班"), 1, 2, 3, "1-8", "教 301");

        List<Conflict> conflicts = ConflictDetector.detect(candidate, List.of(existing));

        assertThat(conflicts).extracting(Conflict::getType)
                .containsExactlyInAnyOrder("TEACHER", "CLASS", "CLASSROOM");
        assertThat(conflicts).allMatch(c -> c.getScheduleId().equals(11L));
        assertThat(conflicts).extracting(Conflict::getMessage)
                .anyMatch(m -> m.contains("数据结构") && m.contains("周一"))
                .anyMatch(m -> m.contains("计算机 2024-1 班"))
                .anyMatch(m -> m.contains("教 301"));
    }

    @Test
    void ignoresSelfWhenUpdatingSameSchedule() {
        ConflictDetector.Slot existing = slot(11L, 1L, "数据结构", 1L,
                Map.of(), 1, 1, 2, "1-16", "教 301");
        ConflictDetector.Slot candidate = slot(11L, 1L, "数据结构", 1L,
                Map.of(), 1, 1, 2, "1-16", "教 301");

        assertThat(ConflictDetector.detect(candidate, List.of(existing))).isEmpty();
    }

    @Test
    void noConflictWhenWeekRangesDoNotOverlap() {
        ConflictDetector.Slot existing = slot(1L, 1L, "数据结构", 1L,
                Map.of(1L, "计算机 2024-1 班"), 1, 1, 2, "1-8", "教 301");
        ConflictDetector.Slot candidate = slot(null, 2L, "新课程", 1L,
                Map.of(1L, "计算机 2024-1 班"), 1, 1, 2, "9-16", "教 301");

        assertThat(ConflictDetector.detect(candidate, List.of(existing))).isEmpty();
    }

    @Test
    void noConflictWhenSectionsOnlyTouchAtBoundary() {
        // 1-2 和 3-4 是相邻但不重叠，只有 start <= otherEnd && otherStart <= end 才重叠。
        ConflictDetector.Slot existing = slot(1L, 1L, "数据结构", 1L,
                Map.of(1L, "计算机 2024-1 班"), 1, 1, 2, "1-16", "教 301");
        ConflictDetector.Slot candidate = slot(null, 2L, "新课程", 1L,
                Map.of(1L, "计算机 2024-1 班"), 1, 3, 4, "1-16", "教 301");

        assertThat(ConflictDetector.detect(candidate, List.of(existing))).isEmpty();
    }

    @Test
    void noConflictForDifferentDayOrDifferentRoomAndTeacher() {
        ConflictDetector.Slot existing = slot(1L, 1L, "数据结构", 1L,
                Map.of(1L, "计算机 2024-1 班"), 1, 1, 2, "1-16", "教 301");
        ConflictDetector.Slot otherDay = slot(null, 2L, "新课程", 1L,
                Map.of(1L, "计算机 2024-1 班"), 2, 1, 2, "1-16", "教 301");
        ConflictDetector.Slot noSharedClass = slot(null, 3L, "新课程", 2L,
                Map.of(2L, "软件工程 2024-1 班"), 1, 1, 2, "1-16", "教 302");

        assertThat(ConflictDetector.detect(otherDay, List.of(existing))).isEmpty();
        assertThat(ConflictDetector.detect(noSharedClass, List.of(existing))).isEmpty();
    }

    @Test
    void weekRangeOverlapSupportsMultipleSegments() {
        ConflictDetector.Slot existing = slot(1L, 1L, "数据结构", 1L,
                Map.of(), 1, 1, 2, "1-8,10-16", "教 301");
        ConflictDetector.Slot oddWeek = slot(null, 2L, "单周课程", 1L,
                Map.of(), 1, 1, 2, "1,3,5,7,9,11,13,15", "教 302");
        ConflictDetector.Slot onlyWeek9 = slot(null, 2L, "单周课程", 1L,
                Map.of(), 1, 1, 2, "9", "教 302");

        assertThat(ConflictDetector.detect(oddWeek, List.of(existing)))
                .extracting(Conflict::getType).containsExactly("TEACHER");
        assertThat(ConflictDetector.detect(onlyWeek9, List.of(existing))).isEmpty();
    }
}
