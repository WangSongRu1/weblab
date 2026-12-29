-- ============================================================
-- EduAdmin 智慧教务管理系统 · 建库建表脚本
-- 维护人：B1（全库结构唯一来源，B2 / I 需要改表须由 B1 合入）
-- 执行方式：mysql -u root -p < sql/schema.sql
-- 数据库：MySQL 8.0，字符集 utf8mb4
-- ============================================================

CREATE DATABASE IF NOT EXISTS eduadmin
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_general_ci;

USE eduadmin;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS recommendation_log;
DROP TABLE IF EXISTS schedule;
DROP TABLE IF EXISTS enrollment;
DROP TABLE IF EXISTS course;
DROP TABLE IF EXISTS student;
DROP TABLE IF EXISTS class_info;
DROP TABLE IF EXISTS teacher;
DROP TABLE IF EXISTS `user`;

-- ------------------------------------------------------------
-- 1. 登录账号表
-- ------------------------------------------------------------
CREATE TABLE `user` (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户主键',
  username      VARCHAR(50)  NOT NULL COMMENT '登录用户名',
  password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码哈希',
  role          VARCHAR(20)  NOT NULL COMMENT '角色：ADMIN / TEACHER / STUDENT',
  real_name     VARCHAR(50)  NOT NULL COMMENT '真实姓名',
  status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT '账号状态：ACTIVE / DISABLED',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_username (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '登录账号表';

-- ------------------------------------------------------------
-- 2. 教师档案表
-- ------------------------------------------------------------
CREATE TABLE teacher (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '教师主键',
  user_id     BIGINT       NULL COMMENT '关联登录账号 user.id（可为空）',
  teacher_no  VARCHAR(20)  NOT NULL COMMENT '工号',
  name        VARCHAR(50)  NOT NULL COMMENT '姓名',
  title       VARCHAR(20)  NULL COMMENT '职称',
  department  VARCHAR(100) NULL COMMENT '所属学院',
  PRIMARY KEY (id),
  UNIQUE KEY uk_teacher_no (teacher_no),
  KEY idx_teacher_user (user_id),
  CONSTRAINT fk_teacher_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '教师档案表';

-- ------------------------------------------------------------
-- 3. 班级表
-- ------------------------------------------------------------
CREATE TABLE class_info (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '班级主键',
  class_name      VARCHAR(100) NOT NULL COMMENT '班级名称',
  major           VARCHAR(100) NULL COMMENT '专业',
  grade           VARCHAR(20)  NULL COMMENT '年级',
  head_teacher_id BIGINT       NULL COMMENT '班主任 teacher.id',
  PRIMARY KEY (id),
  UNIQUE KEY uk_class_name (class_name),
  KEY idx_class_head_teacher (head_teacher_id),
  CONSTRAINT fk_class_head_teacher FOREIGN KEY (head_teacher_id) REFERENCES teacher (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '班级表';

-- ------------------------------------------------------------
-- 4. 学生档案表
-- ------------------------------------------------------------
CREATE TABLE student (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '学生主键',
  user_id     BIGINT       NULL COMMENT '关联登录账号 user.id（可为空）',
  student_no  VARCHAR(20)  NOT NULL COMMENT '学号',
  name        VARCHAR(50)  NOT NULL COMMENT '姓名',
  gender      VARCHAR(10)  NULL COMMENT '性别',
  class_id    BIGINT       NULL COMMENT '所属班级 class_info.id',
  major       VARCHAR(100) NULL COMMENT '专业',
  grade       VARCHAR(20)  NULL COMMENT '年级',
  phone       VARCHAR(20)  NULL COMMENT '联系电话',
  PRIMARY KEY (id),
  UNIQUE KEY uk_student_no (student_no),
  KEY idx_student_user (user_id),
  KEY idx_student_class (class_id),
  CONSTRAINT fk_student_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE SET NULL,
  CONSTRAINT fk_student_class FOREIGN KEY (class_id) REFERENCES class_info (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '学生档案表';

-- ------------------------------------------------------------
-- 5. 课程主表
-- ------------------------------------------------------------
CREATE TABLE course (
  id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '课程主键',
  course_code VARCHAR(20)   NOT NULL COMMENT '课程代码',
  name        VARCHAR(100)  NOT NULL COMMENT '课程名称',
  teacher_id  BIGINT        NULL COMMENT '任课教师 teacher.id',
  credits     DECIMAL(3, 1) NOT NULL DEFAULT 0 COMMENT '学分',
  hours       INT           NOT NULL DEFAULT 0 COMMENT '课时',
  capacity    INT           NOT NULL DEFAULT 0 COMMENT '容量',
  semester    VARCHAR(20)   NULL COMMENT '开课学期，如 2026-2027-1',
  status      VARCHAR(20)   NOT NULL DEFAULT 'OPEN' COMMENT '开设状态：OPEN 开设中 / CLOSED 已停开',
  PRIMARY KEY (id),
  UNIQUE KEY uk_course_code (course_code),
  KEY idx_course_teacher (teacher_id),
  CONSTRAINT fk_course_teacher FOREIGN KEY (teacher_id) REFERENCES teacher (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '课程主表';

-- ------------------------------------------------------------
-- 6. 选课与成绩表（业务维护：B2）
-- ------------------------------------------------------------
CREATE TABLE enrollment (
  id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '选课记录主键',
  student_id  BIGINT        NOT NULL COMMENT '学生 student.id',
  course_id   BIGINT        NOT NULL COMMENT '课程 course.id',
  semester    VARCHAR(20)   NOT NULL DEFAULT '2026-2027-1' COMMENT '学期',
  score       DECIMAL(5, 2) NULL COMMENT '成绩（NULL 表示未录入）',
  enroll_time DATETIME      NULL COMMENT '选课时间',
  status      VARCHAR(20)   NOT NULL DEFAULT 'NORMAL' COMMENT '状态：NORMAL / WITHDRAWN',
  PRIMARY KEY (id),
  UNIQUE KEY uk_enrollment_student_course (student_id, course_id, semester),
  KEY idx_enrollment_course (course_id),
  CONSTRAINT fk_enrollment_student FOREIGN KEY (student_id) REFERENCES student (id),
  CONSTRAINT fk_enrollment_course FOREIGN KEY (course_id) REFERENCES course (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '选课与成绩表';

-- ------------------------------------------------------------
-- 7. 排课表（业务维护：B2）
-- ------------------------------------------------------------
CREATE TABLE schedule (
  id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '排课主键',
  course_id     BIGINT      NOT NULL COMMENT '课程 course.id',
  weekday       TINYINT     NOT NULL COMMENT '星期 1-7（周一至周日）',
  start_section TINYINT     NOT NULL COMMENT '开始节次 1-12',
  end_section   TINYINT     NOT NULL COMMENT '结束节次 1-12',
  week_range    VARCHAR(20) NOT NULL DEFAULT '1-16' COMMENT '周次范围',
  classroom     VARCHAR(50) NULL COMMENT '教室',
  PRIMARY KEY (id),
  KEY idx_schedule_course (course_id),
  CONSTRAINT fk_schedule_course FOREIGN KEY (course_id) REFERENCES course (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '排课表';

-- ------------------------------------------------------------
-- 8. 推荐记录表（可选，创新岗 I 使用）
-- ------------------------------------------------------------
CREATE TABLE recommendation_log (
  id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '记录主键',
  student_id BIGINT       NOT NULL COMMENT '学生 student.id',
  course_id  BIGINT       NOT NULL COMMENT '推荐课程 course.id',
  reason     VARCHAR(500) NULL COMMENT '推荐理由',
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '生成时间',
  PRIMARY KEY (id),
  KEY idx_recommendation_student (student_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '智能推荐记录表（可选）';

SET FOREIGN_KEY_CHECKS = 1;
