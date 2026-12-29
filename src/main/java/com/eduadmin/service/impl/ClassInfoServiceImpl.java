package com.eduadmin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eduadmin.common.ApiException;
import com.eduadmin.common.PageResult;
import com.eduadmin.entity.ClassInfo;
import com.eduadmin.mapper.ClassInfoMapper;
import com.eduadmin.mapper.TeacherMapper;
import com.eduadmin.service.ClassInfoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ClassInfoServiceImpl implements ClassInfoService {

    private final ClassInfoMapper classInfoMapper;
    private final TeacherMapper teacherMapper;

    @Override
    public PageResult<ClassInfo> page(long page, long size, String keyword) {
        Page<ClassInfo> p = new Page<>(Math.max(1, page), Math.min(100, Math.max(1, size)));
        return PageResult.of(classInfoMapper.selectPageVO(p, trimToNull(keyword)));
    }

    @Override
    public ClassInfo create(ClassInfo classInfo) {
        normalize(classInfo);
        classInfo.setId(null);
        checkTeacher(classInfo.getHeadTeacherId());
        if (classInfoMapper.exists(new LambdaQueryWrapper<ClassInfo>()
                .eq(ClassInfo::getClassName, classInfo.getClassName()))) {
            throw new ApiException(409, "班级名称已存在");
        }
        classInfoMapper.insert(classInfo);
        return classInfoMapper.selectDetail(classInfo.getId());
    }

    @Override
    public ClassInfo update(Long id, ClassInfo classInfo) {
        if (classInfoMapper.selectById(id) == null) {
            throw new ApiException(404, "班级不存在");
        }
        normalize(classInfo);
        checkTeacher(classInfo.getHeadTeacherId());
        boolean duplicated = classInfoMapper.exists(new LambdaQueryWrapper<ClassInfo>()
                .eq(ClassInfo::getClassName, classInfo.getClassName())
                .ne(ClassInfo::getId, id));
        if (duplicated) {
            throw new ApiException(409, "班级名称已存在");
        }
        classInfo.setId(id);
        classInfoMapper.updateById(classInfo);
        return classInfoMapper.selectDetail(id);
    }

    @Override
    public void delete(Long id) {
        if (classInfoMapper.selectById(id) == null) {
            throw new ApiException(404, "班级不存在");
        }
        if (classInfoMapper.countStudents(id) > 0) {
            throw new ApiException(409, "该班级下仍有学生，无法删除");
        }
        classInfoMapper.deleteById(id);
    }

    private void checkTeacher(Long headTeacherId) {
        if (headTeacherId == null || teacherMapper.selectById(headTeacherId) == null) {
            throw new ApiException(400, "班主任不存在");
        }
    }

    private void normalize(ClassInfo classInfo) {
        if (classInfo.getClassName() != null) {
            classInfo.setClassName(classInfo.getClassName().trim());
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
