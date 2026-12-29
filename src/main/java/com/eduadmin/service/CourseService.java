package com.eduadmin.service;

import com.eduadmin.common.PageResult;
import com.eduadmin.entity.Course;

public interface CourseService {

    PageResult<Course> page(long page, long size, String keyword, String category);

    Course create(Course course);

    Course update(Long id, Course course);

    void delete(Long id);
}
