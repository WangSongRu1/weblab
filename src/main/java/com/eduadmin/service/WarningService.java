package com.eduadmin.service;

import com.eduadmin.domain.GradeCalculator;
import com.eduadmin.dto.WarningItem;
import com.eduadmin.entity.ClassInfo;
import com.eduadmin.entity.Course;
import com.eduadmin.entity.Enrollment;
import com.eduadmin.entity.Student;
import com.eduadmin.mapper.ClassInfoMapper;
import com.eduadmin.mapper.CourseMapper;
import com.eduadmin.mapper.EnrollmentMapper;
import com.eduadmin.mapper.StudentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 学业预警（B2）。规则与前端 mock.js 一致：
 * <ul>
 *     <li>不及格课程数 &gt;= 2：HIGH，原因列明不及格课程；</li>
 *     <li>否则 GPA &lt; 2.0：MEDIUM；</li>
 *     <li>GPA 按学分加权，空成绩不参与；</li>
 *     <li>两者同时满足时按高风险归类，避免同一学生重复出现。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class WarningService {

    private static final BigDecimal GPA_WARNING_LINE = new BigDecimal("2.0");
    private static final int FAIL_COUNT_HIGH = 2;

    private final StudentMapper studentMapper;
    private final ClassInfoMapper classInfoMapper;
    private final CourseMapper courseMapper;
    private final EnrollmentMapper enrollmentMapper;

    @Value("${eduadmin.current-semester:2026-2027-1}")
    private String currentSemester;

    @Transactional(readOnly = true)
    public List<WarningItem> listWarnings() {
        Map<Long, Course> courseById = new HashMap<>();
        for (Course course : courseMapper.selectList(null)) {
            courseById.put(course.getId(), course);
        }
        Map<Long, String> classNames = new HashMap<>();
        for (ClassInfo classInfo : classInfoMapper.selectList(null)) {
            classNames.put(classInfo.getId(), classInfo.getClassName());
        }
        Map<Long, List<Enrollment>> enrollmentByStudent = new HashMap<>();
        for (Enrollment enrollment : enrollmentMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<Enrollment>lambdaQuery()
                        .eq(Enrollment::getStatus, "NORMAL")
                        .eq(Enrollment::getSemester, currentSemester))) {
            enrollmentByStudent.computeIfAbsent(enrollment.getStudentId(), k -> new ArrayList<>()).add(enrollment);
        }

        List<Student> students = new ArrayList<>(studentMapper.selectList(null));
        students.sort(Comparator.comparing(Student::getId));
        List<WarningItem> warnings = new ArrayList<>();
        for (Student student : students) {
            List<Enrollment> mine = enrollmentByStudent.getOrDefault(student.getId(), List.of());
            BigDecimal gpa = GradeCalculator.gpa(mine, courseById);

            List<Enrollment> failed = mine.stream()
                    .filter(GradeCalculator::isFailed)
                    .sorted(Comparator.comparing(Enrollment::getCourseId))
                    .toList();
            int failCount = failed.size();
            List<String> failCourses = failed.stream()
                    .map(e -> courseById.get(e.getCourseId()))
                    .filter(c -> c != null)
                    .map(Course::getName)
                    .toList();
            boolean high = failCount >= FAIL_COUNT_HIGH;
            boolean lowGpa = gpa != null && gpa.compareTo(GPA_WARNING_LINE) < 0;
            if (!high && !lowGpa) {
                continue;
            }

            WarningItem item = new WarningItem();
            item.setStudentId(student.getId());
            item.setStudentNo(student.getStudentNo());
            item.setName(student.getName());
            item.setClassName(classNames.getOrDefault(student.getClassId(), "-"));
            item.setGpa(gpa);
            item.setFailCount(failCount);
            item.setFailCourses(failCourses);
            item.setWarn(true);
            item.setLevel(high ? "HIGH" : "MEDIUM");
            item.setReason(high
                    ? "不及格课程 " + failCount + " 门（" + String.join("、", failCourses) + "）"
                    : "GPA " + gpa.stripTrailingZeros().toPlainString() + " 低于 2.0");
            warnings.add(item);
        }
        return warnings;
    }
}
