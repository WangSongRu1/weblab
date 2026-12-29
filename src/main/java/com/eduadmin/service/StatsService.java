package com.eduadmin.service;

import com.eduadmin.domain.GradeCalculator;
import com.eduadmin.dto.CoursePopularity;
import com.eduadmin.dto.OverviewStats;
import com.eduadmin.dto.ScoreDistributionItem;
import com.eduadmin.entity.Course;
import com.eduadmin.entity.Enrollment;
import com.eduadmin.entity.Student;
import com.eduadmin.mapper.ClassInfoMapper;
import com.eduadmin.mapper.CourseMapper;
import com.eduadmin.mapper.EnrollmentMapper;
import com.eduadmin.mapper.StudentMapper;
import com.eduadmin.mapper.TeacherMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 看板统计（B2）：字段名以当前前端 dashboard.js 的读取方式为准。
 */
@Service
@RequiredArgsConstructor
public class StatsService {

    private final StudentMapper studentMapper;
    private final TeacherMapper teacherMapper;
    private final CourseMapper courseMapper;
    private final ClassInfoMapper classInfoMapper;
    private final EnrollmentMapper enrollmentMapper;
    private final WarningService warningService;

    @Value("${eduadmin.current-semester:2026-2027-1}")
    private String currentSemester;

    @Transactional(readOnly = true)
    public OverviewStats overview() {
        List<Student> students = studentMapper.selectList(null);
        List<Course> courses = courseMapper.selectList(null);
        List<Enrollment> enrollments = enrollmentMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<Enrollment>lambdaQuery()
                        .eq(Enrollment::getStatus, "NORMAL")
                        .eq(Enrollment::getSemester, currentSemester));

        Map<Long, Course> courseById = new HashMap<>();
        for (Course course : courses) {
            courseById.put(course.getId(), course);
        }
        Map<Long, List<Enrollment>> byStudent = new HashMap<>();
        for (Enrollment enrollment : enrollments) {
            byStudent.computeIfAbsent(enrollment.getStudentId(), k -> new ArrayList<>()).add(enrollment);
        }
        double gpaSum = 0.0;
        int gpaCount = 0;
        for (Student student : students) {
            BigDecimal gpa = GradeCalculator.gpa(
                    byStudent.getOrDefault(student.getId(), List.of()), courseById);
            if (gpa != null) {
                gpaSum += gpa.doubleValue();
                gpaCount++;
            }
        }
        double avgGpa = gpaCount == 0 ? 0.0
                : BigDecimal.valueOf(gpaSum / gpaCount).setScale(2, RoundingMode.HALF_UP).doubleValue();

        long openCourses = courses.stream()
                .filter(c -> "OPEN".equalsIgnoreCase(c.getStatus()))
                .count();
        return new OverviewStats(
                students.size(),
                count(teacherMapper.selectCount(null)),
                courses.size(),
                count(classInfoMapper.selectCount(null)),
                enrollments.size(),
                warningService.listWarnings().size(),
                avgGpa,
                openCourses
        );
    }

    @Transactional(readOnly = true)
    public List<ScoreDistributionItem> scoreDistribution() {
        // 顺序与前端 mock.js 的柱状图顺序一致：高分段 -> 低分段。
        String[] labels = {"90-100", "80-89", "70-79", "60-69", "不及格"};
        long[] counts = new long[labels.length];
        for (Enrollment enrollment : enrollmentMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<Enrollment>lambdaQuery()
                        .eq(Enrollment::getStatus, "NORMAL")
                        .eq(Enrollment::getSemester, currentSemester))) {
            if (enrollment.getScore() == null) {
                continue;
            }
            double score = enrollment.getScore().doubleValue();
            if (score >= 90) counts[0]++;
            else if (score >= 80) counts[1]++;
            else if (score >= 70) counts[2]++;
            else if (score >= 60) counts[3]++;
            else counts[4]++;
        }
        List<ScoreDistributionItem> result = new ArrayList<>(labels.length);
        for (int i = 0; i < labels.length; i++) {
            result.add(new ScoreDistributionItem(labels[i], counts[i]));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<CoursePopularity> coursePopularity() {
        // B1 的 CourseMapper 不提供“选课热度 Top10”，B2 用双方都有的基础数据自行聚合：
        // 选课人数降序；人数相同按课程 id 升序，保证结果稳定。
        Map<Long, Long> countByCourse = new HashMap<>();
        for (Enrollment enrollment : enrollmentMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<Enrollment>lambdaQuery()
                        .eq(Enrollment::getStatus, "NORMAL")
                        .eq(Enrollment::getSemester, currentSemester))) {
            countByCourse.merge(enrollment.getCourseId(), 1L, Long::sum);
        }
        List<Course> courses = new ArrayList<>(courseMapper.selectList(null));
        courses.sort(Comparator.comparing(Course::getId));
        return courses.stream()
                .map(course -> {
                    CoursePopularity item = new CoursePopularity();
                    item.setName(course.getName());
                    item.setCount(countByCourse.getOrDefault(course.getId(), 0L));
                    return item;
                })
                .sorted(Comparator.comparing(CoursePopularity::getCount).reversed())
                .limit(10)
                .toList();
    }

    private long count(Long value) {
        return value == null ? 0L : value;
    }
}
