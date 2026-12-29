DROP TABLE IF EXISTS schedule;
DROP TABLE IF EXISTS enrollment;
DROP TABLE IF EXISTS course;
DROP TABLE IF EXISTS class_info;
DROP TABLE IF EXISTS teacher;
DROP TABLE IF EXISTS student;
DROP TABLE IF EXISTS `user`;

CREATE TABLE `user` (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL,
    real_name VARCHAR(50),
    status VARCHAR(20) NOT NULL,
    CONSTRAINT uk_user_username UNIQUE (username)
);

CREATE TABLE student (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT,
    student_no VARCHAR(30) NOT NULL,
    name VARCHAR(50) NOT NULL,
    gender VARCHAR(10),
    class_id BIGINT,
    major VARCHAR(80),
    grade VARCHAR(20),
    phone VARCHAR(30),
    CONSTRAINT uk_student_no UNIQUE (student_no)
);

CREATE TABLE teacher (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT,
    teacher_no VARCHAR(30) NOT NULL,
    name VARCHAR(50) NOT NULL,
    title VARCHAR(30),
    department VARCHAR(80),
    CONSTRAINT uk_teacher_no UNIQUE (teacher_no)
);

CREATE TABLE class_info (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    class_name VARCHAR(80) NOT NULL,
    major VARCHAR(80),
    grade VARCHAR(20),
    head_teacher_id BIGINT
);

CREATE TABLE course (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    course_code VARCHAR(30) NOT NULL,
    name VARCHAR(80) NOT NULL,
    teacher_id BIGINT,
    credits DECIMAL(4,1) NOT NULL,
    hours INT,
    capacity INT NOT NULL,
    semester VARCHAR(30) NOT NULL,
    status VARCHAR(20) NOT NULL,
    CONSTRAINT uk_course_code UNIQUE (course_code)
);

CREATE TABLE enrollment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    semester VARCHAR(30) NOT NULL,
    score DECIMAL(5,2),
    enroll_time DATETIME,
    status VARCHAR(20) NOT NULL,
    CONSTRAINT uk_enrollment_unique UNIQUE (student_id, course_id, semester)
);

CREATE TABLE schedule (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    course_id BIGINT NOT NULL,
    weekday INT NOT NULL,
    start_section INT NOT NULL,
    end_section INT NOT NULL,
    week_range VARCHAR(100) NOT NULL,
    classroom VARCHAR(80) NOT NULL,
    class_id BIGINT
);
