package com.eduadmin.domain;

import com.eduadmin.entity.Course;
import com.eduadmin.entity.Enrollment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Map;

/**
 * 与前端 mock.js 完全一致的 GPA 口径：绩点映射后按学分加权平均，返回 null 表示暂无成绩。
 *
 * <pre>
 * 90+ =4.0, 85+ =3.7, 82+ =3.3, 78+ =3.0, 75+ =2.7,
 * 72+ =2.3, 68+ =2.0, 64+ =1.5, 60+ =1.0, 其余 =0
 * </pre>
 */
public final class GradeCalculator {

    private GradeCalculator() {
    }

    public static boolean isScored(Enrollment enrollment) {
        return enrollment != null && enrollment.getScore() != null
                && !"WITHDRAWN".equals(enrollment.getStatus());
    }

    public static boolean isPassed(Enrollment enrollment) {
        return isScored(enrollment) && enrollment.getScore().compareTo(BigDecimal.valueOf(60)) >= 0;
    }

    public static boolean isFailed(Enrollment enrollment) {
        return isScored(enrollment) && enrollment.getScore().compareTo(BigDecimal.valueOf(60)) < 0;
    }

    public static double gradePoint(double score) {
        if (score >= 90) return 4.0;
        if (score >= 85) return 3.7;
        if (score >= 82) return 3.3;
        if (score >= 78) return 3.0;
        if (score >= 75) return 2.7;
        if (score >= 72) return 2.3;
        if (score >= 68) return 2.0;
        if (score >= 64) return 1.5;
        if (score >= 60) return 1.0;
        return 0.0;
    }

    /**
     * @param enrollments 某个学生的全部选课记录；空成绩不参与计算
     * @param courseById  课程 id -> 课程（用于取学分）
     * @return 两位小数；没有任何已出分课程时返回 null
     */
    public static BigDecimal gpa(Collection<Enrollment> enrollments, Map<Long, Course> courseById) {
        if (enrollments == null || enrollments.isEmpty()) {
            return null;
        }
        double pointTimesCredits = 0.0;
        double creditsTotal = 0.0;
        for (Enrollment enrollment : enrollments) {
            if (!isScored(enrollment)) {
                continue;
            }
            Course course = courseById.get(enrollment.getCourseId());
            if (course == null || course.getCredits() == null) {
                continue;
            }
            double credits = course.getCredits().doubleValue();
            pointTimesCredits += gradePoint(enrollment.getScore().doubleValue()) * credits;
            creditsTotal += credits;
        }
        if (creditsTotal <= 0.0) {
            return null;
        }
        return BigDecimal.valueOf(pointTimesCredits / creditsTotal)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
