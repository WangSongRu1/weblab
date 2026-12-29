package com.eduadmin.common;

/**
 * 从 JWT 解析出来的当前登录用户。
 *
 * @param userId   user.id
 * @param refId    student.id 或 teacher.id；管理员为 null
 * @param username 登录名
 * @param role     ADMIN / TEACHER / STUDENT
 * @param realName 姓名
 */
public record CurrentUser(Long userId, Long refId, String username, String role, String realName) {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public boolean isTeacher() {
        return "TEACHER".equals(role);
    }

    public boolean isStudent() {
        return "STUDENT".equals(role);
    }
}
