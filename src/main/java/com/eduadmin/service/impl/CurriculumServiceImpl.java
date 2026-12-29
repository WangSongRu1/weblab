package com.eduadmin.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eduadmin.common.ApiException;
import com.eduadmin.common.CurrentUser;
import com.eduadmin.entity.Course;
import com.eduadmin.entity.CurriculumPlan;
import com.eduadmin.entity.Enrollment;
import com.eduadmin.mapper.CourseMapper;
import com.eduadmin.mapper.CurriculumPlanMapper;
import com.eduadmin.mapper.EnrollmentMapper;
import com.eduadmin.mapper.StudentMapper;
import com.eduadmin.service.CurriculumService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** 培养方案进度与按方案选课建议的实现 */
@Service
@RequiredArgsConstructor
public class CurriculumServiceImpl implements CurriculumService {

    private final CurriculumPlanMapper planMapper;
    private final CourseMapper courseMapper;
    private final EnrollmentMapper enrollmentMapper;
    private final StudentMapper studentMapper;

    @Value("${eduadmin.current-semester:2026-2027-1}")
    private String currentSemester;

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> progress(Long requestedStudentId, CurrentUser user) {
        Long studentId = resolveStudentId(requestedStudentId, user);
        List<CurriculumPlan> plans = planMapper.selectList(
                Wrappers.<CurriculumPlan>lambdaQuery().orderByAsc(CurriculumPlan::getSortOrder));
        List<Course> courseViews = courseMapper.selectPageVO(new Page<>(1, 100), null, null).getRecords();
        Map<Long, Course> courseById = courseViews.stream()
                .collect(Collectors.toMap(Course::getId, c -> c, (a, b) -> a));
        List<Enrollment> mine = activeEnrollments(studentId);
        Set<Long> enrolledIds = mine.stream().map(Enrollment::getCourseId).collect(Collectors.toSet());

        BigDecimal totalRequired = BigDecimal.ZERO;
        BigDecimal totalEarned = BigDecimal.ZERO;
        BigDecimal totalSelected = BigDecimal.ZERO;
        List<Map<String, Object>> modules = new ArrayList<>();

        for (CurriculumPlan plan : plans) {
            String category = plan.getCategory();
            BigDecimal required = plan.getRequiredCredits() == null ? BigDecimal.ZERO : plan.getRequiredCredits();
            List<Course> categoryCourses = courseViews.stream()
                    .filter(c -> category.equals(c.getCategory()))
                    .sorted(Comparator.comparing(Course::getId))
                    .toList();
            List<Enrollment> taken = mine.stream()
                    .filter(e -> category.equals(courseCategory(courseById.get(e.getCourseId()))))
                    .toList();
            BigDecimal earned = sumCredits(taken, courseById, true);
            BigDecimal selected = sumCredits(taken, courseById, false);
            BigDecimal gap = required.subtract(earned).max(BigDecimal.ZERO);
            int percent = required.signum() == 0 ? 100
                    : Math.min(100, earned.multiply(BigDecimal.valueOf(100))
                            .divide(required, 0, RoundingMode.HALF_UP).intValue());
            String status = earned.compareTo(required) >= 0 ? "COMPLETED"
                    : (!taken.isEmpty() ? "IN_PROGRESS" : "NOT_STARTED");

            totalRequired = totalRequired.add(required);
            totalEarned = totalEarned.add(earned);
            totalSelected = totalSelected.add(selected);

            Map<String, Object> module = new LinkedHashMap<>();
            module.put("category", category);
            module.put("requiredCredits", scale1(required));
            module.put("earnedCredits", scale1(earned));
            module.put("selectedCredits", scale1(selected));
            module.put("gapCredits", scale1(gap));
            module.put("selectedCourses", taken.size());
            module.put("courseCount", categoryCourses.size());
            module.put("minCourses", plan.getMinCourses() == null ? 0 : plan.getMinCourses());
            module.put("isRequired", Integer.valueOf(1).equals(plan.getIsRequired()));
            module.put("description", plan.getDescription());
            module.put("sortOrder", plan.getSortOrder());
            module.put("progress", percent);
            module.put("status", status);
            module.put("candidates", candidates(categoryCourses, enrolledIds, 6));
            modules.add(module);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("studentId", studentId);
        result.put("semester", currentSemester);
        result.put("requiredCredits", scale1(totalRequired));
        result.put("earnedCredits", scale1(totalEarned));
        result.put("selectedCredits", scale1(totalSelected));
        result.put("completionRate", totalRequired.signum() == 0 ? 0
                : Math.min(100, totalEarned.multiply(BigDecimal.valueOf(100))
                        .divide(totalRequired, 0, RoundingMode.HALF_UP).intValue()));
        result.put("modules", modules);
        result.put("algorithm", "CURRICULUM_PLAN_V1");
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> suggestions(String category, Long requestedStudentId, CurrentUser user) {
        Long studentId = resolveStudentId(requestedStudentId, user);
        if (category == null || category.isBlank()
                || !planMapper.exists(Wrappers.<CurriculumPlan>lambdaQuery()
                        .eq(CurriculumPlan::getCategory, category.trim()))) {
            throw new ApiException(400, "未知的培养方案分类");
        }
        List<Course> courseViews = courseMapper.selectPageVO(new Page<>(1, 100), null, null).getRecords();
        Set<Long> enrolledIds = activeEnrollments(studentId).stream()
                .map(Enrollment::getCourseId).collect(Collectors.toSet());
        List<Course> categoryCourses = courseViews.stream()
                .filter(c -> category.trim().equals(c.getCategory()))
                .toList();
        return candidates(categoryCourses, enrolledIds, 50);
    }

    private List<Map<String, Object>> candidates(List<Course> courses, Set<Long> enrolledIds, int limit) {
        return courses.stream()
                .filter(c -> "OPEN".equals(c.getStatus()))
                .filter(c -> !enrolledIds.contains(c.getId()))
                .filter(c -> c.getRemaining() == null || c.getRemaining() > 0)
                .sorted(Comparator.comparing((Course c) -> c.getCredits() == null ? BigDecimal.ZERO : c.getCredits()).reversed()
                        .thenComparing(c -> c.getRemaining() == null ? 0L : c.getRemaining(), Comparator.reverseOrder())
                        .thenComparing(Course::getId))
                .limit(limit)
                .map(c -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("courseId", c.getId());
                    item.put("courseCode", c.getCourseCode());
                    item.put("courseName", c.getName());
                    item.put("category", c.getCategory());
                    item.put("credits", c.getCredits());
                    item.put("teacherName", c.getTeacherName());
                    item.put("remaining", c.getRemaining());
                    item.put("capacity", c.getCapacity());
                    return item;
                })
                .toList();
    }

    private List<Enrollment> activeEnrollments(Long studentId) {
        return enrollmentMapper.selectList(Wrappers.<Enrollment>lambdaQuery()
                .eq(Enrollment::getStudentId, studentId)
                .eq(Enrollment::getStatus, "NORMAL")
                .eq(Enrollment::getSemester, currentSemester));
    }

    private String courseCategory(Course course) {
        return course == null ? null : course.getCategory();
    }

    private BigDecimal sumCredits(List<Enrollment> list, Map<Long, Course> courseById, boolean passedOnly) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Enrollment e : list) {
            if (passedOnly && (e.getScore() == null
                    || e.getScore().compareTo(BigDecimal.valueOf(60)) < 0)) {
                continue;
            }
            Course course = courseById.get(e.getCourseId());
            if (course != null && course.getCredits() != null) {
                sum = sum.add(course.getCredits());
            }
        }
        return sum;
    }

    private BigDecimal scale1(BigDecimal value) {
        return value.setScale(1, RoundingMode.HALF_UP);
    }

    private Long resolveStudentId(Long requested, CurrentUser user) {
        if (user.isStudent()) {
            if (user.refId() == null) throw new ApiException(403, "当前账号未关联学生档案");
            if (requested != null && !Objects.equals(requested, user.refId())) {
                throw new ApiException(403, "只能查看本人的培养方案");
            }
            return user.refId();
        }
        if (!user.isAdmin() && !user.isTeacher()) throw new ApiException(403, "无权限");
        if (requested == null || studentMapper.selectById(requested) == null) {
            throw new ApiException(404, "学生不存在");
        }
        return requested;
    }
}
