-- 集成测试用最小数据集（密码哈希：admin=admin123，其余=123456）
INSERT INTO `user` (id, username, password_hash, role, real_name, status) VALUES
(1, 'admin', '$2a$10$vsCGoGsKQcBmcNWgSQEJu.iNdq8s9xJp72UW0WSdwv75h.Eh8AZse', 'ADMIN', '系统管理员', 'ACTIVE'),
(1001, 'teacher01', '$2a$10$ZwcMBbTvDnSqCtuq2JlQWufdaPYoeFpg2tipwRI6Pkt6ud82MHuq2', 'TEACHER', '王建国', 'ACTIVE'),
(1002, 'student01', '$2a$10$ZwcMBbTvDnSqCtuq2JlQWufdaPYoeFpg2tipwRI6Pkt6ud82MHuq2', 'STUDENT', '李明轩', 'ACTIVE'),
(1003, 'student02', '$2a$10$ZwcMBbTvDnSqCtuq2JlQWufdaPYoeFpg2tipwRI6Pkt6ud82MHuq2', 'STUDENT', '王雨桐', 'ACTIVE');

INSERT INTO teacher (id, user_id, teacher_no, name, title, department) VALUES
(1, 1001, 'T001', '王建国', '教授', '计算机科学与技术学院');

INSERT INTO class_info (id, class_name, major, grade, head_teacher_id) VALUES
(1, '计算机 2024-1 班', '计算机科学与技术', '2024', 1);

INSERT INTO student (id, user_id, student_no, name, gender, class_id, major, grade, phone) VALUES
(1, 1002, 'S2024001', '李明轩', '男', 1, '计算机科学与技术', '2024', '13810000000'),
(2, 1003, 'S2024002', '王雨桐', '女', 1, '计算机科学与技术', '2024', '13810000137');

INSERT INTO course (id, course_code, name, teacher_id, credits, hours, capacity, semester, status) VALUES
(1, 'CS101', '数据结构', 1, 4.0, 64, 60, '2026-2027-1', 'OPEN');

INSERT INTO enrollment (id, student_id, course_id, semester, score, enroll_time, status) VALUES
(1, 1, 1, '2026-2027-1', 88, '2026-09-05 10:01', 'NORMAL');

INSERT INTO schedule (id, course_id, weekday, start_section, end_section, week_range, classroom) VALUES
(1, 1, 1, 1, 2, '1-16', '教 301');
