package com.eduadmin.service;

import com.eduadmin.common.PageResult;
import com.eduadmin.entity.Teacher;

public interface TeacherService {

    PageResult<Teacher> page(long page, long size, String keyword);

    Teacher create(Teacher teacher);

    Teacher update(Long id, Teacher teacher);

    void delete(Long id);
}
