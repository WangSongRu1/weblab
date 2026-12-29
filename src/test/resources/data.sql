INSERT INTO `user` (id, username, password_hash, role, real_name, status) VALUES
 (1, 'admin', '$2a$10$aHt/ZYxsciGma2mPQKaL.eaMh3.HD3K0klzW.v3usAWXiqpMrLgWa', 'ADMIN', '系统管理员', 'ACTIVE'),
 (2, 'teacher01', '$2a$10$Rk.WV1o5DWp5M55ZIDIdjOp2pvfCLWaL5MXNloYuq3zYfQG660iJq', 'TEACHER', '王建国', 'ACTIVE'),
 (3, 'teacher02', '$2a$10$Rk.WV1o5DWp5M55ZIDIdjOp2pvfCLWaL5MXNloYuq3zYfQG660iJq', 'TEACHER', '李秀兰', 'ACTIVE'),
 (4, 'student01', '$2a$10$Rk.WV1o5DWp5M55ZIDIdjOp2pvfCLWaL5MXNloYuq3zYfQG660iJq', 'STUDENT', '李小明', 'ACTIVE'),
 (5, 'student02', '$2a$10$Rk.WV1o5DWp5M55ZIDIdjOp2pvfCLWaL5MXNloYuq3zYfQG660iJq', 'STUDENT', '王小红', 'ACTIVE'),
 (6, 'student03', '$2a$10$Rk.WV1o5DWp5M55ZIDIdjOp2pvfCLWaL5MXNloYuq3zYfQG660iJq', 'STUDENT', '张小白', 'ACTIVE'),
 (7, 'student04', '$2a$10$Rk.WV1o5DWp5M55ZIDIdjOp2pvfCLWaL5MXNloYuq3zYfQG660iJq', 'STUDENT', '赵小刚', 'ACTIVE');

INSERT INTO teacher (id, user_id, teacher_no, name, title, department) VALUES
 (1, 2, 'T001', '王建国', '教授', '计算机学院'),
 (2, 3, 'T002', '李秀兰', '副教授', '计算机学院');

INSERT INTO class_info (id, class_name, major, grade, head_teacher_id) VALUES
 (1, '计算机 2024-1 班', '计算机科学与技术', '2024', 1),
 (2, '软件工程 2024-1 班', '软件工程', '2024', 2);

INSERT INTO student (id, user_id, student_no, name, gender, class_id, major, grade, phone) VALUES
 (1, 4, 'S2024001', '李小明', '男', 1, '计算机科学与技术', '2024', '13800000001'),
 (2, 5, 'S2024002', '王小红', '女', 1, '计算机科学与技术', '2024', '13800000002'),
 (3, 6, 'S2024003', '张小白', '男', 2, '软件工程', '2024', '13800000003'),
 (4, 7, 'S2024004', '赵小刚', '男', 2, '软件工程', '2024', '13800000004');

INSERT INTO course (id, course_code, name, teacher_id, credits, hours, capacity, semester, status) VALUES
 (1, 'CS101', '数据结构', 1, 4.0, 64, 30, '2026-2027-1', 'OPEN'),
 (2, 'CS102', '操作系统', 2, 4.0, 64, 30, '2026-2027-1', 'OPEN'),
 (3, 'PE101', '体育(一)', 1, 1.0, 32, 30, '2026-2027-1', 'OPEN'),
 (4, 'CS104', '数据库系统', 2, 3.5, 56, 2, '2026-2027-1', 'OPEN'),
 (5, 'EL101', '大学英语', 2, 2.0, 32, 30, '2026-2027-1', 'OPEN'),
 (6, 'GE101', '中国近现代史纲要', 2, 2.0, 32, 30, '2026-2027-1', 'CLOSED'),
 (7, 'CS105', '新课程设计', 2, 2.0, 32, 30, '2026-2027-1', 'OPEN');

-- 故意保留教师冲突：体育(一) 与 数据结构 都是王建国老师、周一 1-2 节。
INSERT INTO schedule (id, course_id, weekday, start_section, end_section, week_range, classroom, class_id) VALUES
 (1, 1, 1, 1, 2, '1-16', '教 301', NULL),
 (2, 1, 3, 3, 4, '1-16', '教 301', NULL),
 (3, 2, 2, 1, 2, '1-16', '教 302', NULL),
 (4, 3, 1, 1, 2, '1-16', '体育馆', NULL),
 (5, 4, 4, 5, 6, '1-16', '教 304', NULL),
 (6, 5, 5, 3, 4, '1-16', '教 203', NULL);

INSERT INTO enrollment (id, student_id, course_id, semester, score, enroll_time, status) VALUES
 (1, 1, 1, '2026-2027-1', 88, '2026-09-05 10:00:00', 'NORMAL'),
 (2, 1, 2, '2026-2027-1', 92, '2026-09-05 10:00:00', 'NORMAL'),
 (3, 1, 4, '2026-2027-1', 85, '2026-09-05 10:00:00', 'NORMAL'),
 (4, 2, 1, '2026-2027-1', 45, '2026-09-05 10:00:00', 'NORMAL'),
 (5, 2, 2, '2026-2027-1', 38, '2026-09-05 10:00:00', 'NORMAL'),
 (6, 3, 2, '2026-2027-1', 58, '2026-09-05 10:00:00', 'NORMAL'),
 (7, 3, 4, '2026-2027-1', 62, '2026-09-05 10:00:00', 'NORMAL'),
 (8, 3, 5, '2026-2027-1', 61, '2026-09-05 10:00:00', 'NORMAL');
