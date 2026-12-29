package com.eduadmin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eduadmin.common.ApiException;
import com.eduadmin.common.PageResult;
import com.eduadmin.entity.Teacher;
import com.eduadmin.mapper.TeacherMapper;
import com.eduadmin.mapper.UserMapper;
import com.eduadmin.service.TeacherService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TeacherServiceImpl implements TeacherService {

    private final TeacherMapper teacherMapper;
    private final UserMapper userMapper;

    @Override
    public PageResult<Teacher> page(long page, long size, String keyword) {
        Page<Teacher> p = new Page<>(Math.max(1, page), Math.min(100, Math.max(1, size)));
        LambdaQueryWrapper<Teacher> wrapper = new LambdaQueryWrapper<>();
        String kw = keyword == null ? "" : keyword.trim();
        if (!kw.isEmpty()) {
            wrapper.and(w -> w.like(Teacher::getTeacherNo, kw)
                    .or().like(Teacher::getName, kw)
                    .or().like(Teacher::getTitle, kw)
                    .or().like(Teacher::getDepartment, kw));
        }
        wrapper.orderByAsc(Teacher::getId);
        return PageResult.of(teacherMapper.selectPage(p, wrapper));
    }

    @Override
    public Teacher create(Teacher teacher) {
        normalize(teacher);
        teacher.setId(null);
        if (teacherMapper.exists(new LambdaQueryWrapper<Teacher>()
                .eq(Teacher::getTeacherNo, teacher.getTeacherNo()))) {
            throw new ApiException(409, "工号已存在");
        }
        teacherMapper.insert(teacher);
        return teacherMapper.selectById(teacher.getId());
    }

    @Override
    public Teacher update(Long id, Teacher teacher) {
        if (teacherMapper.selectById(id) == null) {
            throw new ApiException(404, "教师不存在");
        }
        normalize(teacher);
        boolean duplicated = teacherMapper.exists(new LambdaQueryWrapper<Teacher>()
                .eq(Teacher::getTeacherNo, teacher.getTeacherNo())
                .ne(Teacher::getId, id));
        if (duplicated) {
            throw new ApiException(409, "工号已存在");
        }
        teacher.setId(id);
        teacher.setUserId(null); // 关联登录账号不允许通过编辑接口修改
        teacherMapper.updateById(teacher);
        return teacherMapper.selectById(id);
    }

    @Override
    public void delete(Long id) {
        Teacher exist = teacherMapper.selectById(id);
        if (exist == null) {
            throw new ApiException(404, "教师不存在");
        }
        if (teacherMapper.countCourses(id) > 0) {
            throw new ApiException(409, "该教师仍承担课程，无法删除");
        }
        if (teacherMapper.countHeadClasses(id) > 0) {
            throw new ApiException(409, "该教师担任班主任，无法删除");
        }
        teacherMapper.deleteById(id);
        if (exist.getUserId() != null) {
            userMapper.deleteById(exist.getUserId());
        }
    }

    private void normalize(Teacher teacher) {
        if (teacher.getTeacherNo() != null) {
            teacher.setTeacherNo(teacher.getTeacherNo().trim());
        }
        if (teacher.getName() != null) {
            teacher.setName(teacher.getName().trim());
        }
    }
}
