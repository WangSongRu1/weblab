package com.eduadmin.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.eduadmin.common.ApiException;
import com.eduadmin.common.CurrentUser;
import com.eduadmin.common.JwtUtil;
import com.eduadmin.dto.LoginRequest;
import com.eduadmin.dto.LoginResponse;
import com.eduadmin.dto.MeResponse;
import com.eduadmin.entity.Student;
import com.eduadmin.entity.Teacher;
import com.eduadmin.entity.User;
import com.eduadmin.mapper.StudentMapper;
import com.eduadmin.mapper.TeacherMapper;
import com.eduadmin.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final StudentMapper studentMapper;
    private final TeacherMapper teacherMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public LoginResponse login(LoginRequest request) {
        String username = request.getUsername() == null ? "" : request.getUsername().trim();
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, username));
        if (user == null || user.getPasswordHash() == null
                || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new ApiException(400, "用户名或密码错误");
        }
        if ("DISABLED".equalsIgnoreCase(user.getStatus())) {
            throw new ApiException(403, "账号已被禁用");
        }
        CurrentUser current = toCurrentUser(user);
        return new LoginResponse(
                jwtUtil.generateToken(current.userId(), current.username(), current.role(), current.refId()),
                current.role(), current.realName(),
                current.userId(), current.refId());
    }

    public MeResponse me(CurrentUser current) {
        User user = userMapper.selectById(current.userId());
        if (user == null) {
            throw new ApiException(401, "用户不存在或登录已过期");
        }
        if ("DISABLED".equalsIgnoreCase(user.getStatus())) {
            throw new ApiException(403, "账号已被禁用");
        }
        CurrentUser latest = toCurrentUser(user);
        return new MeResponse(latest.userId(), latest.username(), latest.role(),
                latest.realName(), latest.refId());
    }

    private CurrentUser toCurrentUser(User user) {
        Long refId = null;
        if ("STUDENT".equals(user.getRole())) {
            Student student = studentMapper.selectOne(
                    Wrappers.<Student>lambdaQuery().eq(Student::getUserId, user.getId()));
            refId = student == null ? null : student.getId();
        } else if ("TEACHER".equals(user.getRole())) {
            Teacher teacher = teacherMapper.selectOne(
                    Wrappers.<Teacher>lambdaQuery().eq(Teacher::getUserId, user.getId()));
            refId = teacher == null ? null : teacher.getId();
        }
        return new CurrentUser(user.getId(), refId, user.getUsername(), user.getRole(), user.getRealName());
    }
}
