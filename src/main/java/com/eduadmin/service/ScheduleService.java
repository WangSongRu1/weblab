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
     * 贪心自动排课：只为完全没有课表的课程排课。
     *
     * <p>每门课每周需要 round(学时 / 32) 条双节课（四舍五入且最少 1 条），依次尝试周一至周五
     * 1-2、3-4、5-6、7-8、9-10 节；每个时段优先尝试容量足够且最小的空闲教室。
     * 每放入一条立即加入占用表，因此本次已排的课程之间、与历史课表之间都不会产生
     * 任何教师/班级/教室冲突。排不下的课程返回可读原因，不影响其他课程落库。</p>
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
        courses.sort(Comparator.comparing(Course::getId));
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
        // 优先使用容量刚好够的小教室，把大教室留给人数更多的课程。
        roomPool.sort(Comparator.comparingInt(ScheduleProperties.Room::getCapacity));

        for (Course course : unscheduled) {
            int hours = course.getHours() == null ? 32 : course.getHours();
            int need = (int) Math.max(1, Math.round(hours / 32.0));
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

            for (int day = 1; day <= 5 && placed < need; day++) {
                for (int start = 1; start <= 10 && placed < need; start += 2) {
                    int end = start + 1;
                    for (ScheduleProperties.Room room : suitableRooms) {
                        ConflictDetector.Slot candidate = new ConflictDetector.Slot(
                                null, course.getId(), course.getName(), course.getTeacherId(), teacherName,
                                classes, day, start, end, DEFAULT_WEEK_RANGE, room.getName());
                        List<Conflict> conflicts = ConflictDetector.detect(candidate, occupied);
                        if (!conflicts.isEmpty()) {
                            for (Conflict conflict : conflicts) {
                                result.getConflicts().add(new AutoScheduleResult.AutoConflict(
                                        course.getName(), course.getId(), conflict.getType(),
                                        conflict.getScheduleId(), conflict.getMessage()));
                            }
                            continue;
                        }

                        Schedule entity = new Schedule();
                        entity.setCourseId(course.getId());
                        entity.setWeekday(day);
                        entity.setStartSection(start);
                        entity.setEndSection(end);
                        entity.setWeekRange(DEFAULT_WEEK_RANGE);
                        entity.setClassroom(room.getName());
                        scheduleMapper.insert(entity);

                        occupied.add(new ConflictDetector.Slot(
                                entity.getId(), course.getId(), course.getName(), course.getTeacherId(),
                                teacherName, classes, day, start, end, DEFAULT_WEEK_RANGE, room.getName()));
                        result.getAssigned().add(new AutoScheduleResult.Assigned(
                                entity.getId(), course.getId(), course.getName(), day, start, end,
                                DEFAULT_WEEK_RANGE, room.getName()));
                        placed++;
                        break;
                    }
                }
            }
            if (placed < need) {
                result.getFailed().add(new AutoScheduleResult.Failed(
                        course.getId(), course.getName(),
                        "可用时段或容量匹配的教室不足（已排 " + placed + "/" + need + "）"));
            }
        }

        if (result.getConflicts().size() > MAX_RETURNED_CONFLICTS) {
            result.setConflicts(new ArrayList<>(
                    result.getConflicts().subList(0, MAX_RETURNED_CONFLICTS)));
        }
        return result;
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
