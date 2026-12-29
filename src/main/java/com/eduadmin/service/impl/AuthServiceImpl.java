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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserMapper userMapper;
    private final StudentMapper studentMapper;
    private final TeacherMapper teacherMapper;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;

    @Value("${eduadmin.security.login-max-failures:5}")
    private int maxFailures;

    @Value("${eduadmin.security.login-lock-minutes:5}")
    private long lockMinutes;

    /** 登录失败计数（内存级，单机演示足够；生产可换 Redis） */
    private final Map<String, LoginAttempt> attempts = new ConcurrentHashMap<>();

    @Override
    public LoginResponse login(LoginRequest request) {
        String username = request.username() == null ? "" : request.username().trim();
        LoginAttempt attempt = attempts.get(username);
        if (attempt != null && attempt.lockedUntil != null && attempt.lockedUntil.isAfter(LocalDateTime.now())) {
            long remain = java.time.Duration.between(LocalDateTime.now(), attempt.lockedUntil).toSeconds();
            throw new ApiException(429, "登录失败次数过多，请 " + Math.max(1, (remain + 59) / 60) + " 分钟后再试");
        }
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        // 密码错误统一返回 400（前端 401 会触发跳转登录页，不能用于账号密码错误）
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            int failures = recordFailure(username);
            if (failures >= maxFailures) {
                throw new ApiException(429, "连续失败 " + failures + " 次，账号已锁定 " + lockMinutes + " 分钟");
            }
            throw new ApiException(400, "用户名或密码错误（连续失败 " + failures + "/" + maxFailures + " 次）");
        }
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new ApiException(403, "账号已被禁用");
        }
        attempts.remove(username);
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

    @Override
    public LoginResponse refresh(Long userId) {
        User user = userId == null ? null : userMapper.selectById(userId);
        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            throw new ApiException(401, "账号已禁用或登录已过期");
        }
        Long refId = resolveRefId(user);
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole(), refId);
        return new LoginResponse(token, user.getRole(), user.getRealName(), user.getId(), refId);
    }

    @Override
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = userId == null ? null : userMapper.selectById(userId);
        if (user == null) {
            throw new ApiException(401, "账号不存在");
        }
        if (!passwordEncoder.matches(request.oldPassword(), user.getPasswordHash())) {
            throw new ApiException(400, "当前密码不正确");
        }
        String newPassword = request.newPassword();
        boolean hasLetter = newPassword.chars().anyMatch(Character::isLetter);
        boolean hasDigit = newPassword.chars().anyMatch(Character::isDigit);
        if (newPassword.length() < 8 || !hasLetter || !hasDigit) {
            throw new ApiException(400, "新密码至少 8 位，且必须同时包含字母和数字");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new ApiException(400, "新密码不能与当前密码相同");
        }
        User update = new User();
        update.setId(user.getId());
        update.setPasswordHash(passwordEncoder.encode(newPassword));
        userMapper.updateById(update);
    }

    /** 记录一次失败：达到阈值则进入锁定期；返回当前连续失败次数 */
    private synchronized int recordFailure(String username) {
        LocalDateTime now = LocalDateTime.now();
        LoginAttempt attempt = attempts.computeIfAbsent(username, k -> new LoginAttempt());
        if (attempt.lockedUntil != null && !attempt.lockedUntil.isAfter(now)) {
            // 锁定已过期，重新计数
            attempt.failures = 0;
            attempt.lockedUntil = null;
        }
        attempt.failures++;
        if (attempt.failures >= maxFailures) {
            attempt.lockedUntil = now.plusMinutes(lockMinutes);
        }
        return attempt.failures;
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

    private static final class LoginAttempt {
        private int failures;
        private LocalDateTime lockedUntil;
    }
}
