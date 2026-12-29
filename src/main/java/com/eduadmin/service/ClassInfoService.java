package com.eduadmin.service;

import com.eduadmin.common.PageResult;
import com.eduadmin.entity.ClassInfo;

public interface ClassInfoService {

    PageResult<ClassInfo> page(long page, long size, String keyword);

    ClassInfo create(ClassInfo classInfo);

    ClassInfo update(Long id, ClassInfo classInfo);

    void delete(Long id);
}
