package com.eduadmin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eduadmin.common.ApiException;
import com.eduadmin.common.PageResult;
import com.eduadmin.entity.Course;
import com.eduadmin.mapper.CourseMapper;
import com.eduadmin.mapper.TeacherMapper;
import com.eduadmin.service.CourseService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CourseServiceImpl implements CourseService {

    private final CourseMapper courseMapper;
    private final TeacherMapper teacherMapper;

    @Override
    public PageResult<Course> page(long page, long size, String keyword, String category) {
        Page<Course> p = new Page<>(Math.max(1, page), Math.min(100, Math.max(1, size)));
        return PageResult.of(courseMapper.selectPageVO(p, trimToNull(keyword), trimToNull(category)));
    }

    @Override
    public Course create(Course course) {
        normalize(course);
        course.setId(null);
        checkTeacher(course.getTeacherId());
        if (courseMapper.exists(new LambdaQueryWrapper<Course>()
                .eq(Course::getCourseCode, course.getCourseCode()))) {
            throw new ApiException(409, "课程代码已存在");
        }
        if (course.getSemester() == null || course.getSemester().isBlank()) {
            course.setSemester("2026-2027-1");
        }
        if (course.getStatus() == null || course.getStatus().isBlank()) {
            course.setStatus("OPEN");
        }
        courseMapper.insert(course);
        return courseMapper.selectDetail(course.getId());
    }

    @Override
    public Course update(Long id, Course course) {
        if (courseMapper.selectById(id) == null) {
            throw new ApiException(404, "课程不存在");
        }
        normalize(course);
        checkTeacher(course.getTeacherId());
        boolean duplicated = courseMapper.exists(new LambdaQueryWrapper<Course>()
                .eq(Course::getCourseCode, course.getCourseCode())
                .ne(Course::getId, id));
        if (duplicated) {
            throw new ApiException(409, "课程代码已存在");
        }
        course.setId(id);
        courseMapper.updateById(course);
        return courseMapper.selectDetail(id);
    }

    @Override
    public void delete(Long id) {
        if (courseMapper.selectById(id) == null) {
            throw new ApiException(404, "课程不存在");
        }
        if (courseMapper.countEnrollments(id) > 0) {
            throw new ApiException(409, "该课程已存在选课记录，无法删除");
        }
        if (courseMapper.countSchedules(id) > 0) {
            throw new ApiException(409, "该课程已有排课记录，无法删除");
        }
        courseMapper.deleteById(id);
    }

    private void checkTeacher(Long teacherId) {
        if (teacherId == null || teacherMapper.selectById(teacherId) == null) {
            throw new ApiException(400, "任课教师不存在");
        }
    }

    private void normalize(Course course) {
        if (course.getCourseCode() != null) {
            course.setCourseCode(course.getCourseCode().trim());
        }
        if (course.getName() != null) {
            course.setName(course.getName().trim());
        }
        if (course.getCategory() == null || course.getCategory().isBlank()) {
            course.setCategory("专业选修");
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
