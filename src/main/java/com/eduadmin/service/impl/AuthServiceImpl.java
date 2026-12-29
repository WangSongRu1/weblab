package com.eduadmin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduadmin.common.ApiException;
import com.eduadmin.common.JwtUtil;
import com.eduadmin.entity.Student;
import com.eduadmin.entity.Teacher;
import com.eduadmin.entity.User;
import com.eduadmin.mapper.StudentMapper;
import com.eduadmin.mapper.TeacherMapper;
import com.eduadmin.mapper.UserMapper;
import com.eduadmin.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserMapper userMapper;
    private final StudentMapper studentMapper;
    private final TeacherMapper teacherMapper;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;

    @Override
    public LoginResponse login(LoginRequest request) {
        String username = request.username() == null ? "" : request.username().trim();
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        // 密码错误统一返回 400（前端 401 会触发跳转登录页，不能用于账号密码错误）
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(400, "用户名或密码错误");
        }
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new ApiException(403, "账号已被禁用");
        }
        Long refId = resolveRefId(user);
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole(), refId);
        return new LoginResponse(token, user.getRole(), user.getRealName(), user.getId(), refId);
    }

    @Override
    public CurrentUser me(Long userId) {
        User user = userId == null ? null : userMapper.selectById(userId);
        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            throw new ApiException(401, "账号已禁用或登录已过期");
        }
        return new CurrentUser(user.getId(), user.getUsername(), user.getRole(), user.getRealName(), resolveRefId(user));
    }

    /** 学生/教师账号返回对应档案 id，管理员返回 null */
    private Long resolveRefId(User user) {
        if ("STUDENT".equals(user.getRole())) {
            Student student = studentMapper.selectOne(
                    new LambdaQueryWrapper<Student>().eq(Student::getUserId, user.getId()));
            return student == null ? null : student.getId();
        }
        if ("TEACHER".equals(user.getRole())) {
            Teacher teacher = teacherMapper.selectOne(
                    new LambdaQueryWrapper<Teacher>().eq(Teacher::getUserId, user.getId()));
            return teacher == null ? null : teacher.getId();
        }
        return null;
    }
}
