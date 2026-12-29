package com.eduadmin.service;

import com.eduadmin.common.ApiException;
import com.eduadmin.common.CurrentUser;
import com.eduadmin.config.ScheduleProperties;
import com.eduadmin.domain.ConflictDetector;
import com.eduadmin.domain.WeekRange;
import com.eduadmin.dto.AutoScheduleResult;
import com.eduadmin.dto.Conflict;
import com.eduadmin.dto.ScheduleRequest;
import com.eduadmin.dto.ScheduleView;
import com.eduadmin.entity.ClassInfo;
import com.eduadmin.entity.Course;
import com.eduadmin.entity.Schedule;
import com.eduadmin.entity.Teacher;
import com.eduadmin.mapper.ClassInfoMapper;
import com.eduadmin.mapper.CourseMapper;
import com.eduadmin.mapper.EnrollmentMapper;
import com.eduadmin.mapper.ScheduleMapper;
import com.eduadmin.mapper.TeacherMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 课表查询、手动排课、三重冲突检测与贪心自动排课（B2）。
 */
@Service
@RequiredArgsConstructor
public class ScheduleService {

    private static final String DEFAULT_WEEK_RANGE = "1-16";
    private static final int MAX_RETURNED_CONFLICTS = 20;
    /** 可排的连堂起始节次：1-2、3-4、5-6、7-8、9-10 节 */
    private static final int[] START_SECTIONS = {1, 3, 5, 7, 9};

    private final ScheduleMapper scheduleMapper;
    private final CourseMapper courseMapper;
    private final TeacherMapper teacherMapper;
    private final EnrollmentMapper enrollmentMapper;
    private final ClassInfoMapper classInfoMapper;
    private final ScheduleProperties scheduleProperties;

    /**
     * 管理员可查全量；学生/教师可查个人课表；选课页需要用 courseId 查询某课程的时间，
     * 这是公开课表信息，任何已登录用户都可以按 courseId 查。
     */
    @Transactional(readOnly = true)
    public List<ScheduleView> list(Long studentId, Long teacherId, Long courseId, CurrentUser user) {
        Long scopedStudentId = studentId;
        Long scopedTeacherId = teacherId;

        if (user.isStudent()) {
            if (teacherId != null) {
                throw new ApiException(403, "学生不能按教师查询课表");
            }
            if (studentId != null && !Objects.equals(studentId, user.refId())) {
                throw new ApiException(403, "学生只能查看本人课表");
            }
            if (studentId == null && courseId == null) {
                if (user.refId() == null) {
                    throw new ApiException(403, "当前账号未关联学生档案");
                }
                scopedStudentId = user.refId();
            }
        } else if (user.isTeacher()) {
            if (studentId != null) {
                throw new ApiException(403, "教师不能按学生查询他人课表");
            }
            if (teacherId != null && !Objects.equals(teacherId, user.refId())) {
                throw new ApiException(403, "教师只能查看本人授课课表");
            }
            if (teacherId == null && courseId == null) {
                if (user.refId() == null) {
                    throw new ApiException(403, "当前账号未关联教师档案");
                }
                scopedTeacherId = user.refId();
            }
        } else if (!user.isAdmin()) {
            throw new ApiException(403, "无权限查看课表");
        }

        return scheduleMapper.selectViews(scopedStudentId, scopedTeacherId, courseId);
    }

    @Transactional
    public ScheduleView create(ScheduleRequest request, CurrentUser user) {
        requireAdmin(user, "只有管理员可以排课");
        if (request.getEndSection() < request.getStartSection()) {
            throw new ApiException(400, "结束节次不能小于开始节次");
        }
        String weekRange = normalizeWeekRange(request.getWeekRange());
        String classroom = request.getClassroom() == null ? "" : request.getClassroom().trim();
        if (classroom.isEmpty()) {
            throw new ApiException(400, "教室不能为空");
        }

        Course course = courseMapper.selectById(request.getCourseId());
        if (course == null) {
            throw new ApiException(404, "课程不存在");
        }
        Teacher teacher = course.getTeacherId() == null ? null : teacherMapper.selectById(course.getTeacherId());

        Map<Long, String> classNames = loadClassNames();
        Map<Long, Map<Long, String>> classCache = new HashMap<>();
        // B1 的 schedule 表没有 class_id，班级冲突由该课程选课学生所在班级推导。
        Map<Long, String> classes = deriveClasses(course.getId(), classNames, classCache);

        ConflictDetector.Slot candidate = new ConflictDetector.Slot(
                null, course.getId(), course.getName(), course.getTeacherId(),
                teacher == null ? "教师" : teacher.getName(), classes,
                request.getWeekday(), request.getStartSection(), request.getEndSection(),
                weekRange, classroom);
        List<ConflictDetector.Slot> existing = loadAllSlots(classNames, classCache);
        List<Conflict> conflicts = ConflictDetector.detect(candidate, existing);
        if (!conflicts.isEmpty()) {
            throw new ApiException(409, "排课存在冲突", conflicts);
        }

        Schedule entity = new Schedule();
        entity.setCourseId(course.getId());
        entity.setWeekday(request.getWeekday());
        entity.setStartSection(request.getStartSection());
        entity.setEndSection(request.getEndSection());
        entity.setWeekRange(weekRange);
        entity.setClassroom(classroom);
        scheduleMapper.insert(entity);
        return scheduleMapper.selectViewById(entity.getId());
    }

    @Transactional
    public void delete(Long scheduleId, CurrentUser user) {
        requireAdmin(user, "只有管理员可以删除排课");
        Schedule schedule = scheduleMapper.selectById(scheduleId);
        if (schedule == null) {
            throw new ApiException(404, "排课记录不存在");
        }
        scheduleMapper.deleteById(scheduleId);
    }

    /**
     * 加权评分自动排课（V2）。
     *
     * <p>相比 V1 贪心（只要找到空位就放），V2 做了三件事：</p>
     * <ol>
     *   <li><b>按约束紧度排序</b>：需要节次多、容量大的课程先排，把稀缺的大教室留给最需要的课；</li>
     *   <li><b>候选打分而非先到先得</b>：枚举 周一至周五 × 5 个连堂时段 × 可用教室，对每个无冲突的
     *       候选按「时段偏好、同课程错天、教师日负荷均衡、班级日负荷、教室容量贴合度」加权评分，
     *       取最高分；</li>
     *   <li><b>可解释</b>：为每条排课记录评分和命中的因子（{@code score} / {@code reason}），
     *       并在结果里给出平均分，前端可直接展示"为什么排在这里"。</li>
     * </ol>
     *
     * <p>每放入一条立即加入占用表，因此本次已排课程之间、与历史课表之间都不会出现教师/班级/教室冲突；
     * 排不下的课程返回可读原因，不影响其他课程落库。</p>
     */
    @Transactional
    public AutoScheduleResult auto(CurrentUser user) {
        return auto(user, false);
    }

    @Transactional
    public AutoScheduleResult auto(CurrentUser user, boolean clearCurrentSemester) {
        requireAdmin(user, "只有管理员可以执行自动排课");
        AutoScheduleResult result = new AutoScheduleResult();
        if (clearCurrentSemester) {
            // 演示模式：清空当前学期课表后重排，避免种子数据已排满导致结果为空。
            List<Schedule> existing = scheduleMapper.selectList(null);
            List<Long> currentCourseIds = courseMapper.selectList(null).stream()
                    .filter(c -> "2026-2027-1".equals(c.getSemester()))
                    .map(Course::getId).toList();
            for (Schedule schedule : existing) {
                if (currentCourseIds.contains(schedule.getCourseId())) {
                    scheduleMapper.deleteById(schedule.getId());
                }
            }
        }

        Map<Long, String> classNames = loadClassNames();
        Map<Long, Map<Long, String>> classCache = new HashMap<>();
        Map<Long, Teacher> teacherById = new HashMap<>();
        for (Teacher teacher : teacherMapper.selectList(null)) {
            teacherById.put(teacher.getId(), teacher);
        }

        List<ConflictDetector.Slot> occupied = new ArrayList<>(loadAllSlots(classNames, classCache));
        Set<Long> scheduledCourseIds = new HashSet<>();
        for (ScheduleView view : scheduleMapper.selectAllViews()) {
            scheduledCourseIds.add(view.getCourseId());
        }

        List<Course> courses = new ArrayList<>(courseMapper.selectList(null));
        // 约束紧的课程优先：需要节次多、容量大（能容纳的教室少）的课程先排
        courses.sort(Comparator
                .comparingInt((Course c) -> -sessionsNeeded(c))
                .thenComparingInt(c -> -(c.getCapacity() == null ? 0 : c.getCapacity()))
                .thenComparing(Course::getId));
        List<Course> unscheduled = courses.stream()
                .filter(c -> !scheduledCourseIds.contains(c.getId()))
                .toList();

        if (unscheduled.isEmpty()) {
            return result;
        }
        List<ScheduleProperties.Room> roomPool = new ArrayList<>();
        if (scheduleProperties.getAutoRooms() != null) {
            for (ScheduleProperties.Room room : scheduleProperties.getAutoRooms()) {
                if (room != null && room.getName() != null && !room.getName().isBlank()
                        && room.getCapacity() > 0) {
                    roomPool.add(room);
                }
            }
        }
        roomPool.sort(Comparator.comparingInt(ScheduleProperties.Room::getCapacity));

        int scoreSum = 0;
        int scoreCount = 0;
        for (Course course : unscheduled) {
            int need = sessionsNeeded(course);
            int placed = 0;
            Teacher teacher = course.getTeacherId() == null ? null : teacherById.get(course.getTeacherId());
            String teacherName = teacher == null ? "教师" : teacher.getName();
            Map<Long, String> classes = deriveClasses(course.getId(), classNames, classCache);
            int requiredCapacity = course.getCapacity() == null ? 0 : course.getCapacity();
            List<ScheduleProperties.Room> suitableRooms = roomPool.stream()
                    .filter(room -> room.getCapacity() >= requiredCapacity)
                    .toList();
            if (suitableRooms.isEmpty()) {
                result.getFailed().add(new AutoScheduleResult.Failed(
                        course.getId(), course.getName(),
                        "没有容量不少于 " + requiredCapacity + " 人的教室（已排 0/" + need + "）"));
                continue;
            }

            for (int session = 0; session < need; session++) {
                Best best = null;
                int tried = 0;
                List<Conflict> sampleConflicts = null;
                for (int day = 1; day <= 5; day++) {
                    for (int start : START_SECTIONS) {
                        int end = start + 1;
                        for (ScheduleProperties.Room room : suitableRooms) {
                            tried++;
                            ConflictDetector.Slot candidate = new ConflictDetector.Slot(
                                    null, course.getId(), course.getName(), course.getTeacherId(), teacherName,
                                    classes, day, start, end, DEFAULT_WEEK_RANGE, room.getName());
                            List<Conflict> conflicts = ConflictDetector.detect(candidate, occupied);
                            if (!conflicts.isEmpty()) {
                                if (sampleConflicts == null) {
                                    sampleConflicts = conflicts;
                                }
                                continue;
                            }
                            Scored scored = evaluate(candidate, occupied, room, requiredCapacity);
                            if (best == null || scored.score() > best.score()) {
                                best = new Best(candidate, room, scored.score(), scored.factors());
                            }
                        }
                    }
                }

                if (best == null) {
                    if (sampleConflicts != null) {
                        for (Conflict conflict : sampleConflicts) {
                            result.getConflicts().add(new AutoScheduleResult.AutoConflict(
                                    course.getName(), course.getId(), conflict.getType(),
                                    conflict.getScheduleId(), conflict.getMessage()));
                        }
                    }
                    break;
                }

                Schedule entity = new Schedule();
                entity.setCourseId(course.getId());
                entity.setWeekday(best.candidate().weekday());
                entity.setStartSection(best.candidate().startSection());
                entity.setEndSection(best.candidate().endSection());
                entity.setWeekRange(DEFAULT_WEEK_RANGE);
                entity.setClassroom(best.room().getName());
                scheduleMapper.insert(entity);

                occupied.add(new ConflictDetector.Slot(
                        entity.getId(), course.getId(), course.getName(), course.getTeacherId(),
                        teacherName, classes, best.candidate().weekday(), best.candidate().startSection(),
                        best.candidate().endSection(), DEFAULT_WEEK_RANGE, best.room().getName()));

                String reason = describe(best, requiredCapacity, tried);
                result.getAssigned().add(new AutoScheduleResult.Assigned(
                        entity.getId(), course.getId(), course.getName(),
                        best.candidate().weekday(), best.candidate().startSection(), best.candidate().endSection(),
                        DEFAULT_WEEK_RANGE, best.room().getName(), best.score(), reason));
                scoreSum += best.score();
                scoreCount++;
                placed++;
            }
            if (placed < need) {
                result.getFailed().add(new AutoScheduleResult.Failed(
                        course.getId(), course.getName(),
                        "可用时段或容量匹配的教室不足（已排 " + placed + "/" + need + "）"));
            }
        }

        if (scoreCount > 0) {
            result.setAvgScore(Math.round(scoreSum * 10.0 / scoreCount) / 10.0);
        }
        if (result.getConflicts().size() > MAX_RETURNED_CONFLICTS) {
            result.setConflicts(new ArrayList<>(
                    result.getConflicts().subList(0, MAX_RETURNED_CONFLICTS)));
        }
        return result;
    }

    /** 每门课需要的连堂节次数：round(学时 / 32)，至少 1 次。 */
    private int sessionsNeeded(Course course) {
        int hours = course.getHours() == null ? 32 : course.getHours();
        return (int) Math.max(1, Math.round(hours / 32.0));
    }

    /**
     * 候选评分：基础 100 分，按五个因子加减，分值越大越理想。
     * 所有因子都会写入 reasons，便于前端展示"为什么排在这里"。
     */
    private Scored evaluate(ConflictDetector.Slot candidate, List<ConflictDetector.Slot> occupied,
                            ScheduleProperties.Room room, int requiredCapacity) {
        int score = 100;
        List<String> factors = new ArrayList<>();
        int start = candidate.startSection();
        int sessionLen = candidate.endSection() - start + 1;

        // 1) 时段偏好：上午 > 下午 > 晚课
        if (start <= 4) {
            score += 6;
            factors.add("上午黄金时段");
        } else if (start <= 8) {
            score += 4;
            factors.add("下午时段");
        } else {
            score -= 2;
            factors.add("晚课时段（扣分）");
        }

        // 2) 同课程错天：同一门课尽量分散在不同天
        if (courseOnDay(occupied, candidate.courseId(), candidate.weekday())) {
            score -= 35;
            factors.add("同课程当日已有其他节次（分散到不同天）");
        }

        // 3) 教师日负荷均衡
        int teacherLoad = teacherLoadOn(occupied, candidate.teacherId(), candidate.weekday());
        if (teacherLoad > 0) {
            score -= Math.min(12, teacherLoad * 2);
            factors.add("教师当日已有 " + teacherLoad + " 节（负荷均衡）");
        }
        if (teacherLoad + sessionLen > 4) {
            score -= 8;
            factors.add("教师当日超过 4 节（扣分）");
        }

        // 4) 学生（班级）日负荷：一天不超过 8 节
        int classLoad = classLoadOn(occupied, candidate.classes(), candidate.weekday());
        if (classLoad + sessionLen > 8) {
            score -= 8;
            factors.add("学生当日课程偏多（扣分）");
        }

        // 5) 教室容量贴合度：刚好够用的教室得分更高，避免大教室浪费
        if (requiredCapacity > 0 && room.getCapacity() > 0) {
            double fit = Math.min(1.0, (double) requiredCapacity / room.getCapacity());
            score += (int) Math.round(12 * fit);
            if (fit >= 0.75) {
                factors.add("教室容量贴合（" + room.getCapacity() + " 座容纳 " + requiredCapacity + " 人）");
            } else {
                factors.add("教室余量偏大");
            }
        }
        return new Scored(score, factors);
    }

    private String describe(Best best, int requiredCapacity, int tried) {
        ConflictDetector.Slot c = best.candidate();
        String when = "周" + ConflictDetector.weekdayName(c.weekday())
                + " 第" + c.startSection() + "-" + c.endSection() + "节";
        String detail = best.factors().isEmpty() ? "常规时段" : String.join("、", best.factors());
        return when + " · " + best.room().getName() + "（" + best.room().getCapacity() + " 座 / 需 "
                + requiredCapacity + " 人）· 在 " + tried + " 个候选组合中评分最高 " + best.score()
                + "：" + detail;
    }

    private boolean courseOnDay(List<ConflictDetector.Slot> occupied, Long courseId, int day) {
        for (ConflictDetector.Slot slot : occupied) {
            if (slot.weekday() == day && Objects.equals(slot.courseId(), courseId)) {
                return true;
            }
        }
        return false;
    }

    private int teacherLoadOn(List<ConflictDetector.Slot> occupied, Long teacherId, int day) {
        if (teacherId == null) {
            return 0;
        }
        int load = 0;
        for (ConflictDetector.Slot slot : occupied) {
            if (slot.weekday() == day && teacherId.equals(slot.teacherId())) {
                load += slot.endSection() - slot.startSection() + 1;
            }
        }
        return load;
    }

    private int classLoadOn(List<ConflictDetector.Slot> occupied, Map<Long, String> classes, int day) {
        if (classes == null || classes.isEmpty()) {
            return 0;
        }
        int load = 0;
        for (ConflictDetector.Slot slot : occupied) {
            if (slot.weekday() != day) {
                continue;
            }
            for (Long classId : classes.keySet()) {
                if (slot.classes().containsKey(classId)) {
                    load += slot.endSection() - slot.startSection() + 1;
                    break;
                }
            }
        }
        return load;
    }

    /** 候选评分结果。 */
    private record Scored(int score, List<String> factors) {
    }

    /** 当前最高分的候选。 */
    private record Best(ConflictDetector.Slot candidate, ScheduleProperties.Room room,
                        int score, List<String> factors) {
    }

    private List<ConflictDetector.Slot> loadAllSlots(Map<Long, String> classNames,
                                                     Map<Long, Map<Long, String>> classCache) {
        List<ConflictDetector.Slot> slots = new ArrayList<>();
        for (ScheduleView view : scheduleMapper.selectAllViews()) {
            Map<Long, String> classes = deriveClasses(view.getCourseId(), classNames, classCache);
            slots.add(new ConflictDetector.Slot(
                    view.getId(), view.getCourseId(), view.getCourseName(), view.getTeacherId(),
                    view.getTeacherName(), classes, view.getWeekday(), view.getStartSection(),
                    view.getEndSection(), view.getWeekRange(), view.getClassroom()));
        }
        return slots;
    }

    private Map<Long, String> deriveClasses(Long courseId, Map<Long, String> classNames,
                                            Map<Long, Map<Long, String>> cache) {
        return cache.computeIfAbsent(courseId, id -> {
            Map<Long, String> classes = new LinkedHashMap<>();
            for (Long classId : enrollmentMapper.selectClassIdsByCourseId(id)) {
                if (classId != null) {
                    classes.put(classId, classNames.getOrDefault(classId, "班级#" + classId));
                }
            }
            return Map.copyOf(classes);
        });
    }

    private Map<Long, String> loadClassNames() {
        Map<Long, String> names = new HashMap<>();
        for (ClassInfo classInfo : classInfoMapper.selectList(null)) {
            names.put(classInfo.getId(), classInfo.getClassName());
        }
        return names;
    }

    private String normalizeWeekRange(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ApiException(400, "周次范围不能为空");
        }
        String trimmed = raw.trim();
        try {
            WeekRange.parse(trimmed);
        } catch (IllegalArgumentException ex) {
            throw new ApiException(400, ex.getMessage());
        }
        return trimmed;
    }

    private void requireAdmin(CurrentUser user, String message) {
        if (!user.isAdmin()) {
            throw new ApiException(403, message);
        }
    }
}
