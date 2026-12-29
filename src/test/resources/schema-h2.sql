-- 集成测试用 H2 建表脚本（与 sql/schema.sql 结构一致，去掉 MySQL 专有语法）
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
  created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE teacher (
  id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT       NULL,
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
  phone       VARCHAR(20)  NULL
);

CREATE TABLE course (
  id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  course_code VARCHAR(20)   NOT NULL UNIQUE,
  name        VARCHAR(100)  NOT NULL,
  teacher_id  BIGINT        NULL,
  credits     DECIMAL(3, 1) NOT NULL DEFAULT 0,
  hours       INT           NOT NULL DEFAULT 0,
  capacity    INT           NOT NULL DEFAULT 0,
  semester    VARCHAR(20)   NULL,
  status      VARCHAR(20)   NOT NULL DEFAULT 'OPEN'
);

CREATE TABLE enrollment (
  id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
  student_id  BIGINT        NOT NULL,
  course_id   BIGINT        NOT NULL,
  semester    VARCHAR(20)   NOT NULL DEFAULT '2026-2027-1',
  score       DECIMAL(5, 2) NULL,
  enroll_time TIMESTAMP     NULL,
  status      VARCHAR(20)   NOT NULL DEFAULT 'NORMAL'
);

CREATE TABLE schedule (
  id            BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  course_id     BIGINT      NOT NULL,
  weekday       TINYINT     NOT NULL,
  start_section TINYINT     NOT NULL,
  end_section   TINYINT     NOT NULL,
  week_range    VARCHAR(20) NOT NULL DEFAULT '1-16',
  classroom     VARCHAR(50) NULL
);

CREATE TABLE recommendation_log (
  id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  student_id BIGINT       NOT NULL,
  course_id  BIGINT       NOT NULL,
  reason     VARCHAR(500) NULL,
  created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
