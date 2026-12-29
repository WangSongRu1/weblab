package com.eduadmin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eduadmin.common.ApiException;
import com.eduadmin.common.PageResult;
import com.eduadmin.entity.Student;
import com.eduadmin.entity.User;
import com.eduadmin.mapper.ClassInfoMapper;
import com.eduadmin.mapper.StudentMapper;
import com.eduadmin.mapper.UserMapper;
import com.eduadmin.service.StudentService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudentServiceImpl implements StudentService {

    private final StudentMapper studentMapper;
    private final ClassInfoMapper classInfoMapper;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Value("${eduadmin.account.default-password:123456}")
    private String defaultPassword;

    @Override
    public PageResult<Student> page(long page, long size, String keyword) {
        Page<Student> p = new Page<>(Math.max(1, page), Math.min(100, Math.max(1, size)));
        return PageResult.of(studentMapper.selectPageVO(p, trimToNull(keyword)));
    }

    @Override
    @Transactional
    public Student create(Student student) {
        normalize(student);
        student.setId(null);
        checkClass(student.getClassId());
        if (studentMapper.exists(new LambdaQueryWrapper<Student>()
                .eq(Student::getStudentNo, student.getStudentNo()))) {
            throw new ApiException(409, "学号已存在");
        }
        if (userMapper.exists(new LambdaQueryWrapper<User>().eq(User::getUsername, student.getStudentNo()))) {
            throw new ApiException(409, "该学号已存在登录账号，请先处理原账号");
        }
        User account = new User();
        account.setUsername(student.getStudentNo());
        account.setPasswordHash(passwordEncoder.encode(defaultPassword));
        account.setRole("STUDENT");
        account.setRealName(student.getName());
        account.setStatus("ACTIVE");
        userMapper.insert(account);
        student.setUserId(account.getId());
        studentMapper.insert(student);
        return studentMapper.selectDetail(student.getId());
    }

    @Override
    public Student update(Long id, Student student) {
        if (studentMapper.selectById(id) == null) {
            throw new ApiException(404, "学生不存在");
        }
        normalize(student);
        checkClass(student.getClassId());
        boolean duplicated = studentMapper.exists(new LambdaQueryWrapper<Student>()
                .eq(Student::getStudentNo, student.getStudentNo())
                .ne(Student::getId, id));
        if (duplicated) {
            throw new ApiException(409, "学号已存在");
        }
        student.setId(id);
        student.setUserId(null); // 关联登录账号不允许通过编辑接口修改
        studentMapper.updateById(student);
        return studentMapper.selectDetail(id);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Student exist = studentMapper.selectById(id);
        if (exist == null) {
            throw new ApiException(404, "学生不存在");
        }
        if (studentMapper.countEnrollments(id) > 0) {
            throw new ApiException(409, "该学生存在选课记录，无法删除");
        }
        studentMapper.deleteById(id);
        if (exist.getUserId() != null) {
            userMapper.deleteById(exist.getUserId());
        }
    }

    private void checkClass(Long classId) {
        if (classId == null || classInfoMapper.selectById(classId) == null) {
            throw new ApiException(400, "所属班级不存在");
        }
    }

    private void normalize(Student student) {
        if (student.getStudentNo() != null) {
            student.setStudentNo(student.getStudentNo().trim());
        }
        if (student.getName() != null) {
            student.setName(student.getName().trim());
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
