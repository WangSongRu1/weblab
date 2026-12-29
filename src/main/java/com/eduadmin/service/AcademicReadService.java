package com.eduadmin.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.eduadmin.domain.GradeCalculator;
import com.eduadmin.dto.ScheduleView;
import com.eduadmin.dto.WarningItem;
import com.eduadmin.entity.Course;
import com.eduadmin.entity.Enrollment;
import com.eduadmin.mapper.CourseMapper;
import com.eduadmin.mapper.EnrollmentMapper;
import com.eduadmin.mapper.ScheduleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 给创新岗 I 使用的只读数据入口。
 *
 * <p>I 的推荐、画像、AI 助手只读取这里返回的选课/成绩/课表/预警数据，
 * 不直接依赖 B2 的写业务，也不要为了推荐算法改动 B2 的业务规则。</p>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AcademicReadService {

    private final EnrollmentMapper enrollmentMapper;
    private final CourseMapper courseMapper;
    private final ScheduleMapper scheduleMapper;
    private final WarningService warningService;

    public List<Enrollment> enrollmentsOf(Long studentId) {
        return enrollmentMapper.selectList(Wrappers.<Enrollment>lambdaQuery()
                .eq(Enrollment::getStudentId, studentId)
                .orderByAsc(Enrollment::getCourseId));
    }

    public List<Course> allCourses() {
        return courseMapper.selectList(null);
    }

    public List<Course> openCourses() {
        return courseMapper.selectList(Wrappers.<Course>lambdaQuery().eq(Course::getStatus, "OPEN"));
    }

    public List<ScheduleView> schedulesOfStudent(Long studentId) {
        return scheduleMapper.selectViews(studentId, null, null);
    }

    public List<ScheduleView> schedulesForCourse(Long courseId) {
        return scheduleMapper.selectViews(null, null, courseId);
    }

    /**
     * 与预警、看板完全同一口径：按学分加权的绩点，没有已出分课程时返回 null。
     */
    public BigDecimal gpaOf(Long studentId) {
        Map<Long, Course> courseById = new HashMap<>();
        for (Course course : allCourses()) {
            courseById.put(course.getId(), course);
        }
        return GradeCalculator.gpa(enrollmentsOf(studentId), courseById);
    }

    public List<WarningItem> warnings() {
        return warningService.listWarnings();
    }
}
