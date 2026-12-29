package com.eduadmin.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.eduadmin.common.ApiException;
import com.eduadmin.common.CurrentUser;
import com.eduadmin.common.PageResult;
import com.eduadmin.domain.ConflictDetector;
import com.eduadmin.domain.WeekRange;
import com.eduadmin.dto.EnrollmentCreateRequest;
import com.eduadmin.dto.EnrollmentView;
import com.eduadmin.dto.ScheduleView;
import com.eduadmin.dto.ScoreUpdateRequest;
import com.eduadmin.entity.Course;
import com.eduadmin.entity.Enrollment;
import com.eduadmin.entity.Student;
import com.eduadmin.mapper.CourseMapper;
import com.eduadmin.mapper.EnrollmentMapper;
import com.eduadmin.mapper.ScheduleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 选课—退选—成绩闭环（B2）。
 */
@Service
@RequiredArgsConstructor
public class EnrollmentService {

    private final EnrollmentMapper enrollmentMapper;
    private final CourseMapper courseMapper;
    private final ScheduleMapper scheduleMapper;

    @Value("${eduadmin.enrollment.max-credits:30}")
    private BigDecimal maxCredits;

    /**
     * 分页查询。学生只能看本人；教师只能看自己承担的课程；管理员可看全部。
     */
    @Transactional(readOnly = true)
    public PageResult<EnrollmentView> page(Long studentId, Long courseId, String keyword,
                                           String status, int page, int size, CurrentUser user) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(100, size));
        Long scopedStudentId = studentId;
        Long scopedCourseId = courseId;

        if (user.isStudent()) {
            if (user.refId() == null) {
                throw new ApiException(403, "当前账号未关联学生档案");
            }
            if (studentId != null && !Objects.equals(studentId, user.refId())) {
                throw new ApiException(403, "学生只能查看本人的选课记录");
            }
            scopedStudentId = user.refId();
        } else if (user.isTeacher()) {
            if (studentId != null) {
                throw new ApiException(403, "教师只能按本人所授课程查看选课名单");
            }
            if (courseId == null) {
                throw new ApiException(403, "教师查看选课名单时必须指定课程");
            }
            Course course = courseMapper.selectById(courseId);
            if (course == null) {
                throw new ApiException(404, "课程不存在");
            }
            if (user.refId() == null || !Objects.equals(course.getTeacherId(), user.refId())) {
                throw new ApiException(403, "只能查看本人所授课程的选课名单");
            }
        }

        String kw = keyword == null ? null : keyword.trim();
        if (kw != null && kw.isEmpty()) {
            kw = null;
        }
        String scopedStatus = status == null ? null : status.trim().toUpperCase();
        if (scopedStatus != null && !scopedStatus.isEmpty()
                && !"NORMAL".equals(scopedStatus) && !"WITHDRAWN".equals(scopedStatus)) {
            throw new ApiException(400, "选课状态仅支持 NORMAL 或 WITHDRAWN");
        }
        if (scopedStatus != null && scopedStatus.isEmpty()) {
            scopedStatus = null;
        }
        long total = enrollmentMapper.countViews(scopedStudentId, scopedCourseId, kw, scopedStatus);
        if (total == 0) {
            return pageResult(List.of(), 0, safePage, safeSize);
        }
        int offset = (safePage - 1) * safeSize;
        List<EnrollmentView> list = enrollmentMapper.selectViews(
                scopedStudentId, scopedCourseId, kw, scopedStatus, offset, safeSize);
        return pageResult(list, total, safePage, safeSize);
    }

    /**
     * 选课核心事务。
     *
     * <p>先锁学生行、再锁课程行，统一加锁顺序可让同一学生的并发选课、同一课程的并发抢名额
     * 都串行执行；配合唯一索引，避免超卖和重复选课。时间冲突、学分上限在同一事务中校验。</p>
     */
    @Transactional
    public EnrollmentView enroll(EnrollmentCreateRequest request, CurrentUser user) {
        Long studentId = resolveStudentId(request.getStudentId(), user);

        // 固定加锁顺序：student -> course。
        Student student = enrollmentMapper.selectStudentForUpdate(studentId);
        if (student == null) {
            throw new ApiException(404, "学生不存在");
        }
        Course course = enrollmentMapper.selectCourseForUpdate(request.getCourseId());
        if (course == null) {
            throw new ApiException(404, "课程不存在");
        }

        if (!"OPEN".equalsIgnoreCase(course.getStatus())) {
            throw new ApiException(409, "课程「" + course.getName() + "」当前未开放选课");
        }

        Enrollment previous = enrollmentMapper.selectOne(Wrappers.<Enrollment>lambdaQuery()
                .eq(Enrollment::getStudentId, studentId)
                .eq(Enrollment::getCourseId, course.getId())
                .orderByDesc(Enrollment::getId).last("LIMIT 1"));
        if (previous != null && "NORMAL".equals(previous.getStatus())) {
            throw new ApiException(409, "已选过该课程，请勿重复选课");
        }

        Long enrolled = enrollmentMapper.selectCount(Wrappers.<Enrollment>lambdaQuery()
                .eq(Enrollment::getCourseId, course.getId())
                .eq(Enrollment::getSemester, course.getSemester())
                .eq(Enrollment::getStatus, "NORMAL"));
        int capacity = course.getCapacity() == null ? 0 : course.getCapacity();
        if (enrolled != null && enrolled >= capacity) {
            throw new ApiException(409, "课程「" + course.getName() + "」容量已满（" + capacity + " 人）");
        }

        assertNoTimeConflict(studentId, course);

        List<Enrollment> myEnrollments = enrollmentMapper.selectList(
                Wrappers.<Enrollment>lambdaQuery()
                        .eq(Enrollment::getStudentId, studentId)
                        .eq(Enrollment::getSemester, course.getSemester())
                        .eq(Enrollment::getStatus, "NORMAL"));
        BigDecimal currentCredits = totalCredits(myEnrollments);
        BigDecimal targetCredits = course.getCredits() == null ? BigDecimal.ZERO : course.getCredits();
        if (maxCredits != null && currentCredits.add(targetCredits).compareTo(maxCredits) > 0) {
            throw new ApiException(409, "选课将超过学分上限（" + maxCredits.stripTrailingZeros().toPlainString() + " 学分）");
        }

        Enrollment enrollment = previous == null ? new Enrollment() : previous;
        enrollment.setStudentId(studentId);
        enrollment.setCourseId(course.getId());
        enrollment.setSemester(course.getSemester());
        enrollment.setScore(null);
        enrollment.setEnrollTime(LocalDateTime.now().withNano(0));
        enrollment.setStatus("NORMAL");
        if (previous == null) {
            try {
                enrollmentMapper.insert(enrollment);
            } catch (DuplicateKeyException ex) {
                throw new ApiException(409, "已选过该课程，请勿重复选课");
            }
        } else {
            // 复用退选记录，兼容现有唯一索引，同时保留选课历史。
            enrollmentMapper.updateById(enrollment);
        }
        return enrollmentMapper.selectViewById(enrollment.getId());
    }

    @Transactional
    public void drop(Long enrollmentId, CurrentUser user) {
        Enrollment enrollment = enrollmentMapper.selectById(enrollmentId);
        if (enrollment == null) {
            throw new ApiException(404, "选课记录不存在");
        }
        if (user.isStudent()) {
            if (user.refId() == null || !Objects.equals(enrollment.getStudentId(), user.refId())) {
                throw new ApiException(403, "只能退选本人的课程");
            }
        } else if (!user.isAdmin()) {
            throw new ApiException(403, "只有学生本人或管理员可以退选");
        }
        if (enrollment.getScore() != null) {
            throw new ApiException(409, "该课程已录入成绩，不能退选");
        }
        if (!"NORMAL".equals(enrollment.getStatus())) {
            throw new ApiException(409, "该课程已经退选");
        }
        // 保留记录用于审计与重新选课；统计只计入 NORMAL 状态。
        enrollment.setStatus("WITHDRAWN");
        enrollmentMapper.updateById(enrollment);
    }

    /**
     * 教师只能改本人承担课程的成绩，管理员可改全部；学生不可改成绩。
     */
    @Transactional
    public EnrollmentView updateScore(Long enrollmentId, ScoreUpdateRequest request, CurrentUser user) {
        if (user.isStudent()) {
            throw new ApiException(403, "学生不能修改成绩");
        }
        Enrollment enrollment = enrollmentMapper.selectById(enrollmentId);
        if (enrollment == null) {
            throw new ApiException(404, "选课记录不存在");
        }
        Course course = courseMapper.selectById(enrollment.getCourseId());
        if (course == null) {
            throw new ApiException(404, "课程不存在");
        }
        if (user.isTeacher() && (user.refId() == null || !Objects.equals(course.getTeacherId(), user.refId()))) {
            throw new ApiException(403, "只能录入本人所授课程的成绩");
        }

        BigDecimal score = request.getScore();
        if (score != null
                && (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(BigDecimal.valueOf(100)) > 0)) {
            throw new ApiException(400, "成绩必须是 0-100 的数字");
        }
        if (score != null) {
            score = score.setScale(2, RoundingMode.HALF_UP);
        }
        // 必须显式 set：MyBatis-Plus 的 updateById 默认会忽略值为 null 的字段，
        // 否则前端的“清空成绩”看似成功，数据库却还保留旧分数。
        enrollmentMapper.update(null, Wrappers.<Enrollment>lambdaUpdate()
                .eq(Enrollment::getId, enrollmentId)
                .set(Enrollment::getScore, score));
        return enrollmentMapper.selectViewById(enrollmentId);
    }

    private Long resolveStudentId(Long requestedStudentId, CurrentUser user) {
        if (user.isStudent()) {
            if (user.refId() == null) {
                throw new ApiException(403, "当前账号未关联学生档案");
            }
            if (requestedStudentId != null && !Objects.equals(requestedStudentId, user.refId())) {
                throw new ApiException(403, "只能为本人选课");
            }
            return user.refId();
        }
        if (!user.isAdmin()) {
            throw new ApiException(403, "只有学生本人或管理员可以选课");
        }
        if (requestedStudentId == null) {
            throw new ApiException(400, "学生不能为空");
        }
        return requestedStudentId;
    }

    private BigDecimal totalCredits(List<Enrollment> enrollments) {
        if (enrollments == null || enrollments.isEmpty()) {
            return BigDecimal.ZERO;
        }
        Map<Long, Course> courses = new HashMap<>();
        for (Course c : courseMapper.selectBatchIds(
                enrollments.stream().map(Enrollment::getCourseId).distinct().toList())) {
            courses.put(c.getId(), c);
        }
        BigDecimal total = BigDecimal.ZERO;
        for (Enrollment e : enrollments) {
            if (!"NORMAL".equals(e.getStatus())) {
                continue;
            }
            Course c = courses.get(e.getCourseId());
            if (c != null && c.getCredits() != null) {
                total = total.add(c.getCredits());
            }
        }
        return total;
    }

    private PageResult<EnrollmentView> pageResult(List<EnrollmentView> list,
                                                   long total, long page, long size) {
        PageResult<EnrollmentView> result = new PageResult<>();
        result.setList(list);
        result.setTotal(total);
        result.setPage(page);
        result.setSize(size);
        return result;
    }

    private void assertNoTimeConflict(Long studentId, Course targetCourse) {
        List<ScheduleView> mySchedules = scheduleMapper.selectViews(studentId, null, null);
        if (mySchedules.isEmpty()) {
            return;
        }
        List<ScheduleView> targetSchedules = scheduleMapper.selectViews(null, null, targetCourse.getId());
        if (targetSchedules.isEmpty()) {
            return;
        }
        for (ScheduleView candidate : targetSchedules) {
            for (ScheduleView selected : mySchedules) {
                if (schedulesOverlap(candidate, selected)) {
                    throw new ApiException(409, String.format(
                            "与已选课程「%s」时间冲突（周%s 第%d-%d 节）",
                            selected.getCourseName(), ConflictDetector.weekdayName(candidate.getWeekday()),
                            candidate.getStartSection(), candidate.getEndSection()));
                }
            }
        }
    }

    private boolean schedulesOverlap(ScheduleView left, ScheduleView right) {
        if (!Objects.equals(left.getWeekday(), right.getWeekday())) {
            return false;
        }
        if (!ConflictDetector.sectionsOverlap(left.getStartSection(), left.getEndSection(),
                right.getStartSection(), right.getEndSection())) {
            return false;
        }
        try {
            return WeekRange.overlaps(left.getWeekRange(), right.getWeekRange());
        } catch (IllegalArgumentException ex) {
            // 脏数据不应让选课事务抛 500；保守按时间冲突处理，要求管理员先修正周次。
            return true;
        }
    }
}
