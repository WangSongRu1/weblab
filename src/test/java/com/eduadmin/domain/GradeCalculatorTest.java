package com.eduadmin.domain;

import com.eduadmin.entity.Course;
import com.eduadmin.entity.Enrollment;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GradeCalculatorTest {

    private Course course(long id, String credits) {
        Course course = new Course();
        course.setId(id);
        course.setCredits(new BigDecimal(credits));
        return course;
    }

    private Enrollment enrollment(long id, long courseId, Integer score) {
        Enrollment enrollment = new Enrollment();
        enrollment.setId(id);
        enrollment.setCourseId(courseId);
        enrollment.setScore(score == null ? null : BigDecimal.valueOf(score));
        return enrollment;
    }

    @Test
    void gradePointMatchesMockScaleAtBoundaries() {
        assertThat(GradeCalculator.gradePoint(100)).isEqualTo(4.0);
        assertThat(GradeCalculator.gradePoint(90)).isEqualTo(4.0);
        assertThat(GradeCalculator.gradePoint(89.99)).isEqualTo(3.7);
        assertThat(GradeCalculator.gradePoint(85)).isEqualTo(3.7);
        assertThat(GradeCalculator.gradePoint(82)).isEqualTo(3.3);
        assertThat(GradeCalculator.gradePoint(78)).isEqualTo(3.0);
        assertThat(GradeCalculator.gradePoint(75)).isEqualTo(2.7);
        assertThat(GradeCalculator.gradePoint(72)).isEqualTo(2.3);
        assertThat(GradeCalculator.gradePoint(68)).isEqualTo(2.0);
        assertThat(GradeCalculator.gradePoint(64)).isEqualTo(1.5);
        assertThat(GradeCalculator.gradePoint(60)).isEqualTo(1.0);
        assertThat(GradeCalculator.gradePoint(59.99)).isEqualTo(0.0);
        assertThat(GradeCalculator.gradePoint(0)).isEqualTo(0.0);
    }

    @Test
    void gpaIsCreditWeightedAndIgnoresUnscoredCourses() {
        Map<Long, Course> courses = Map.of(
                1L, course(1, "4.0"),
                2L, course(2, "3.0"),
                3L, course(3, "1.0")
        );
        // 4.0*4 + 1.0*3 + 0*1 = 19; 总学分 8 => 2.375 => 2.38
        List<Enrollment> enrollments = List.of(
                enrollment(1, 1, 92),
                enrollment(2, 2, 61),
                enrollment(3, 3, 50),
                enrollment(4, 2, null)
        );
        assertThat(GradeCalculator.gpa(enrollments, courses))
                .isEqualByComparingTo("2.38");
    }

    @Test
    void nullWhenThereAreNoScoredEnrollments() {
        Map<Long, Course> courses = Map.of(1L, course(1, "4.0"));
        assertThat(GradeCalculator.gpa(List.of(enrollment(1, 1, null)), courses)).isNull();
        assertThat(GradeCalculator.gpa(List.of(), courses)).isNull();
    }

    @Test
    void passAndFailBranches() {
        assertThat(GradeCalculator.isFailed(enrollment(1, 1, 59))).isTrue();
        assertThat(GradeCalculator.isPassed(enrollment(1, 1, 60))).isTrue();
        assertThat(GradeCalculator.isFailed(enrollment(1, 1, 60))).isFalse();
        assertThat(GradeCalculator.isFailed(enrollment(1, 1, null))).isFalse();
        assertThat(GradeCalculator.isPassed(enrollment(1, 1, null))).isFalse();
    }
}
