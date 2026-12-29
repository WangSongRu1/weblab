-- 集成测试用 H2 建表脚本（与 sql/schema.sql 结构一致，去掉 MySQL 专有语法）
DROP TABLE IF EXISTS curriculum_plan;
DROP TABLE IF EXISTS recommendation_log;
DROP TABLE IF EXISTS schedule;
DROP TABLE IF EXISTS enrollment;
DROP TABLE IF EXISTS course;
DROP TABLE IF EXISTS student;
DROP TABLE IF EXISTS class_info;
DROP TABLE IF EXISTS teacher;
DROP TABLE IF EXISTS `user`;

CREATE TABLE `user` (
  id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  username      VARCHAR(50)  NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  role          VARCHAR(20)  NOT NULL,
  real_name     VARCHAR(50)  NOT NULL,
  status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
  created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT chk_user_role CHECK (role IN ('ADMIN', 'TEACHER', 'STUDENT')),
  CONSTRAINT chk_user_status CHECK (status IN ('ACTIVE', 'DISABLED'))
);

CREATE TABLE teacher (
  id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT       NULL UNIQUE,
  teacher_no  VARCHAR(20)  NOT NULL UNIQUE,
  name        VARCHAR(50)  NOT NULL,
  title       VARCHAR(20)  NULL,
  department  VARCHAR(100) NULL
);

CREATE TABLE class_info (
  id              BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  class_name      VARCHAR(100) NOT NULL UNIQUE,
  major           VARCHAR(100) NULL,
  grade           VARCHAR(20)  NULL,
  head_teacher_id BIGINT       NULL
);

CREATE TABLE student (
  id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT       NULL,
  student_no  VARCHAR(20)  NOT NULL UNIQUE,
  name        VARCHAR(50)  NOT NULL,
  gender      VARCHAR(10)  NULL,
  class_id    BIGINT       NULL,
  major       VARCHAR(100) NULL,
  grade       VARCHAR(20)  NULL,
  phone       VARCHAR(20)  NULL,
  CONSTRAINT chk_student_gender CHECK (gender IS NULL OR gender IN ('男', '女', '其他'))
);

CREATE TABLE course (
  id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  course_code VARCHAR(20)   NOT NULL UNIQUE,
  name        VARCHAR(100)  NOT NULL,
  teacher_id  BIGINT        NULL,
  credits     DECIMAL(3, 1) NOT NULL DEFAULT 0,
  hours       INT           NOT NULL DEFAULT 0,
  capacity    INT           NOT NULL DEFAULT 0,
  semester    VARCHAR(20)   NOT NULL DEFAULT '2026-2027-1',
  status      VARCHAR(20)   NOT NULL DEFAULT 'OPEN',
  category    VARCHAR(30)   NOT NULL DEFAULT '专业选修',
  CONSTRAINT chk_course_credits CHECK (credits >= 0 AND credits <= 20),
  CONSTRAINT chk_course_hours CHECK (hours >= 0),
  CONSTRAINT chk_course_capacity CHECK (capacity > 0),
  CONSTRAINT chk_course_status CHECK (status IN ('OPEN', 'CLOSED')),
  CONSTRAINT chk_course_category CHECK (category IN ('通识必修', '学科基础', '专业核心', '专业选修', '实践环节'))
);

CREATE TABLE curriculum_plan (
  id               BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  category         VARCHAR(30)   NOT NULL UNIQUE,
  required_credits DECIMAL(4, 1) NOT NULL,
  min_courses      INT           NOT NULL DEFAULT 0,
  is_required      TINYINT(1)    NOT NULL DEFAULT 0,
  description      VARCHAR(200)  NULL,
  sort_order       INT           NOT NULL DEFAULT 0
);

CREATE TABLE enrollment (
  id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  student_id  BIGINT        NOT NULL,
  course_id   BIGINT        NOT NULL,
  semester    VARCHAR(20)   NOT NULL DEFAULT '2026-2027-1',
  score       DECIMAL(5, 2) NULL,
  enroll_time TIMESTAMP     NULL,
  status      VARCHAR(20)   NOT NULL DEFAULT 'NORMAL',
  CONSTRAINT chk_enrollment_score CHECK (score IS NULL OR (score >= 0 AND score <= 100)),
  CONSTRAINT chk_enrollment_status CHECK (status IN ('NORMAL', 'WITHDRAWN'))
);

CREATE TABLE schedule (
  id            BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  course_id     BIGINT      NOT NULL,
  weekday       TINYINT     NOT NULL,
  start_section TINYINT     NOT NULL,
  end_section   TINYINT     NOT NULL,
  week_range    VARCHAR(60) NOT NULL DEFAULT '1-16',
  classroom     VARCHAR(50) NULL,
  CONSTRAINT chk_schedule_weekday CHECK (weekday BETWEEN 1 AND 7),
  CONSTRAINT chk_schedule_section CHECK (start_section BETWEEN 1 AND 12 AND end_section BETWEEN 1 AND 12),
  CONSTRAINT chk_schedule_section_order CHECK (end_section >= start_section),
  CONSTRAINT chk_schedule_week_range CHECK (CHAR_LENGTH(TRIM(week_range)) > 0)
);

CREATE TABLE recommendation_log (
  id             BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  student_id     BIGINT        NOT NULL,
  course_id      BIGINT        NOT NULL,
  algorithm_type VARCHAR(30)   NOT NULL DEFAULT 'RULE',
  match_score    DECIMAL(5, 2) NOT NULL DEFAULT 0,
  reason         VARCHAR(500)  NULL,
  created_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT chk_recommendation_algorithm CHECK (algorithm_type IN ('RULE', 'LLM')),
  CONSTRAINT chk_recommendation_score CHECK (match_score >= 0 AND match_score <= 100)
);
