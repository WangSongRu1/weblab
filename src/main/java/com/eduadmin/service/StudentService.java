package com.eduadmin.service;

import com.eduadmin.common.PageResult;
import com.eduadmin.entity.Student;

public interface StudentService {

    PageResult<Student> page(long page, long size, String keyword);

    Student create(Student student);

    Student update(Long id, Student student);

    void delete(Long id);
}
