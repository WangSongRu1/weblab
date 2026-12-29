-- ============================================================
-- EduAdmin 智慧教务管理系统 · MySQL 8.0 建库建表脚本
-- 维护人：B1（全库结构唯一来源，B2 / I 需要改表须由 B1 合入）
-- 执行方式：mysql -u root -p < sql/schema.sql
-- 注意：本脚本会删除 eduadmin 库中的同名表，仅用于初始化/重置演示环境。
-- 设计原则：账号与档案分离；业务状态显式记录；外键保证引用完整；
--           唯一键防止重复数据；复合索引支撑分页、选课名额和课表查询。
-- ============================================================

CREATE DATABASE IF NOT EXISTS eduadmin
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_general_ci;

USE eduadmin;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- 视图依赖基表，必须先删除
DROP VIEW IF EXISTS v_student_academic_summary;
DROP VIEW IF EXISTS v_course_enrollment_stats;

DROP TABLE IF EXISTS curriculum_plan;
DROP TABLE IF EXISTS recommendation_log;
DROP TABLE IF EXISTS schedule;
DROP TABLE IF EXISTS enrollment;
DROP TABLE IF EXISTS course;
DROP TABLE IF EXISTS student;
DROP TABLE IF EXISTS class_info;
DROP TABLE IF EXISTS teacher;
DROP TABLE IF EXISTS `user`;

-- ------------------------------------------------------------
-- 1. 登录账号表：只负责认证与角色，不承载学生/教师业务档案
--    一个账号最多关联一份教师档案或学生档案。
-- ------------------------------------------------------------
CREATE TABLE `user` (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户主键',
  username      VARCHAR(50)  NOT NULL COMMENT '登录用户名',
  password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码哈希，禁止存储明文密码',
  role          VARCHAR(20)  NOT NULL COMMENT '角色：ADMIN 管理员 / TEACHER 教师 / STUDENT 学生',
  real_name     VARCHAR(50)  NOT NULL COMMENT '真实姓名',
  status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT '账号状态：ACTIVE 启用 / DISABLED 禁用',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_username (username),
  CONSTRAINT chk_user_role CHECK (role IN ('ADMIN', 'TEACHER', 'STUDENT')),
  CONSTRAINT chk_user_status CHECK (status IN ('ACTIVE', 'DISABLED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '登录账号表';

-- ------------------------------------------------------------
-- 2. 教师档案表
-- ------------------------------------------------------------
CREATE TABLE teacher (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '教师主键',
  user_id     BIGINT       NULL COMMENT '关联登录账号 user.id，可为空',
  teacher_no  VARCHAR(20)  NOT NULL COMMENT '工号',
  name        VARCHAR(50)  NOT NULL COMMENT '姓名',
  title       VARCHAR(20)  NULL COMMENT '职称',
  department  VARCHAR(100) NULL COMMENT '所属学院',
  PRIMARY KEY (id),
  UNIQUE KEY uk_teacher_no (teacher_no),
  UNIQUE KEY uk_teacher_user_id (user_id),
  CONSTRAINT fk_teacher_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '教师档案表';

-- ------------------------------------------------------------
-- 3. 班级表：student.class_id 与排课冲突检测共同使用
-- ------------------------------------------------------------
CREATE TABLE class_info (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '班级主键',
  class_name      VARCHAR(100) NOT NULL COMMENT '班级名称',
  major           VARCHAR(100) NULL COMMENT '专业',
  grade           VARCHAR(20)  NULL COMMENT '年级，如 2024',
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
  user_id     BIGINT       NULL COMMENT '关联登录账号 user.id，可为空',
  student_no  VARCHAR(20)  NOT NULL COMMENT '学号',
  name        VARCHAR(50)  NOT NULL COMMENT '姓名',
  gender      VARCHAR(10)  NULL COMMENT '性别：男 / 女 / 其他',
  class_id    BIGINT       NULL COMMENT '所属班级 class_info.id',
  major       VARCHAR(100) NULL COMMENT '专业',
  grade       VARCHAR(20)  NULL COMMENT '年级，如 2024',
  phone       VARCHAR(20)  NULL COMMENT '联系电话',
  PRIMARY KEY (id),
  UNIQUE KEY uk_student_no (student_no),
  UNIQUE KEY uk_student_user_id (user_id),
  KEY idx_student_class_grade (class_id, grade),
  CONSTRAINT fk_student_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE SET NULL,
  CONSTRAINT fk_student_class FOREIGN KEY (class_id) REFERENCES class_info (id),
  CONSTRAINT chk_student_gender CHECK (gender IS NULL OR gender IN ('男', '女', '其他'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '学生档案表';

-- ------------------------------------------------------------
-- 5. 课程主表：一行代表某学期开设的一门课程
-- ------------------------------------------------------------
CREATE TABLE course (
  id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '课程主键',
  course_code VARCHAR(20)    NOT NULL COMMENT '课程代码',
  name        VARCHAR(100)  NOT NULL COMMENT '课程名称',
  teacher_id  BIGINT        NULL COMMENT '任课教师 teacher.id',
  credits     DECIMAL(3, 1) NOT NULL DEFAULT 0 COMMENT '学分',
  hours       INT           NOT NULL DEFAULT 0 COMMENT '总课时',
  capacity    INT           NOT NULL DEFAULT 0 COMMENT '选课容量',
  semester    VARCHAR(20)   NOT NULL DEFAULT '2026-2027-1' COMMENT '开课学期，如 2026-2027-1',
  status      VARCHAR(20)   NOT NULL DEFAULT 'OPEN' COMMENT '开设状态：OPEN 开设中 / CLOSED 已停开',
  category    VARCHAR(30)   NOT NULL DEFAULT '专业选修' COMMENT '课程分类：通识必修 / 学科基础 / 专业核心 / 专业选修 / 实践环节',
  PRIMARY KEY (id),
  UNIQUE KEY uk_course_code (course_code),
  KEY idx_course_teacher_semester (teacher_id, semester, status),
  KEY idx_course_semester_status (semester, status),
  KEY idx_course_category (category, semester),
  CONSTRAINT fk_course_teacher FOREIGN KEY (teacher_id) REFERENCES teacher (id),
  CONSTRAINT chk_course_credits CHECK (credits >= 0 AND credits <= 20),
  CONSTRAINT chk_course_hours CHECK (hours >= 0),
  CONSTRAINT chk_course_capacity CHECK (capacity > 0),
  CONSTRAINT chk_course_status CHECK (status IN ('OPEN', 'CLOSED')),
  CONSTRAINT chk_course_category CHECK (category IN ('通识必修', '学科基础', '专业核心', '专业选修', '实践环节'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '课程主表';

-- ------------------------------------------------------------
-- 5.1 培养方案模块表：定义各课程分类应修满的学分与修读要求
-- ------------------------------------------------------------
CREATE TABLE curriculum_plan (
  id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  category         VARCHAR(30)   NOT NULL COMMENT '课程分类/培养方案模块',
  required_credits DECIMAL(4, 1) NOT NULL COMMENT '要求修满学分',
  min_courses      INT           NOT NULL DEFAULT 0 COMMENT '建议最少修读门数',
  is_required      TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否必修模块：1 必修 / 0 选修',
  description      VARCHAR(200)  NULL COMMENT '模块说明',
  sort_order       INT           NOT NULL DEFAULT 0 COMMENT '展示顺序',
  PRIMARY KEY (id),
  UNIQUE KEY uk_plan_category (category),
  CONSTRAINT chk_plan_credits CHECK (required_credits >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '培养方案模块要求表';

-- ------------------------------------------------------------
-- 6. 选课与成绩表
--    score 为 NULL 表示尚未录入；0 分是真实成绩，不能与空成绩混淆。
--    退选记录保留为 WITHDRAWN，便于审计；有效选课为 NORMAL。
-- ------------------------------------------------------------
CREATE TABLE enrollment (
  id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '选课记录主键',
  student_id  BIGINT        NOT NULL COMMENT '学生 student.id',
  course_id   BIGINT        NOT NULL COMMENT '课程 course.id',
  semester    VARCHAR(20)   NOT NULL DEFAULT '2026-2027-1' COMMENT '学期',
  score       DECIMAL(5, 2) NULL COMMENT '成绩，0~100；NULL 表示未录入',
  enroll_time DATETIME      NULL COMMENT '选课时间',
  status      VARCHAR(20)   NOT NULL DEFAULT 'NORMAL' COMMENT '状态：NORMAL 有效 / WITHDRAWN 已退选',
  PRIMARY KEY (id),
  UNIQUE KEY uk_enrollment_student_course (student_id, course_id, semester),
  KEY idx_enrollment_course_semester_status (course_id, semester, status),
  KEY idx_enrollment_student_semester_status (student_id, semester, status),
  KEY idx_enrollment_score (score),
  CONSTRAINT fk_enrollment_student FOREIGN KEY (student_id) REFERENCES student (id),
  CONSTRAINT fk_enrollment_course FOREIGN KEY (course_id) REFERENCES course (id),
  CONSTRAINT chk_enrollment_score CHECK (score IS NULL OR (score >= 0 AND score <= 100)),
  CONSTRAINT chk_enrollment_status CHECK (status IN ('NORMAL', 'WITHDRAWN'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '选课与成绩表';

-- ------------------------------------------------------------
-- 7. 排课表：一条记录表示某课程在一个时间段/教室的一次授课安排
--    教师冲突通过 course.teacher_id 推导；班级冲突通过该课程的选课学生推导。
-- ------------------------------------------------------------
CREATE TABLE schedule (
  id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '排课主键',
  course_id     BIGINT      NOT NULL COMMENT '课程 course.id',
  weekday       TINYINT     NOT NULL COMMENT '星期 1~7（周一至周日）',
  start_section TINYINT     NOT NULL COMMENT '开始节次 1~12',
  end_section   TINYINT     NOT NULL COMMENT '结束节次 1~12',
  week_range    VARCHAR(60) NOT NULL DEFAULT '1-16' COMMENT '周次范围，支持 1-16、1-8,10-16、1,3,5-7',
  classroom     VARCHAR(50) NULL COMMENT '教室',
  PRIMARY KEY (id),
  KEY idx_schedule_course (course_id),
  KEY idx_schedule_time_slot (weekday, start_section, end_section),
  KEY idx_schedule_classroom_slot (classroom, weekday, start_section, end_section),
  CONSTRAINT fk_schedule_course FOREIGN KEY (course_id) REFERENCES course (id),
  CONSTRAINT chk_schedule_weekday CHECK (weekday BETWEEN 1 AND 7),
  CONSTRAINT chk_schedule_section CHECK (start_section BETWEEN 1 AND 12 AND end_section BETWEEN 1 AND 12),
  CONSTRAINT chk_schedule_section_order CHECK (end_section >= start_section),
  CONSTRAINT chk_schedule_week_range CHECK (CHAR_LENGTH(TRIM(week_range)) > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '排课表';

-- ------------------------------------------------------------
-- 8. 智能推荐记录表：保存推荐结果，支撑推荐解释与效果复盘
-- ------------------------------------------------------------
CREATE TABLE recommendation_log (
  id             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '记录主键',
  student_id     BIGINT        NOT NULL COMMENT '学生 student.id',
  course_id      BIGINT        NOT NULL COMMENT '推荐课程 course.id',
  algorithm_type VARCHAR(30)   NOT NULL DEFAULT 'RULE' COMMENT '算法类型：RULE 规则 / LLM 大模型',
  match_score    DECIMAL(5, 2) NOT NULL DEFAULT 0 COMMENT '推荐匹配分，0~100',
  reason         VARCHAR(500)  NULL COMMENT '可解释推荐理由',
  created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '生成时间',
  PRIMARY KEY (id),
  KEY idx_recommendation_student_created (student_id, created_at),
  KEY idx_recommendation_course (course_id),
  CONSTRAINT fk_recommendation_student FOREIGN KEY (student_id) REFERENCES student (id) ON DELETE CASCADE,
  CONSTRAINT fk_recommendation_course FOREIGN KEY (course_id) REFERENCES course (id) ON DELETE CASCADE,
  CONSTRAINT chk_recommendation_algorithm CHECK (algorithm_type IN ('RULE', 'LLM')),
  CONSTRAINT chk_recommendation_score CHECK (match_score >= 0 AND match_score <= 100)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '智能推荐记录表';

-- ------------------------------------------------------------
-- 只读统计视图：有效选课按同学期统计，退选记录不占用名额。
-- 当前 Java 业务统计由 Service 聚合；视图可用于 SQL 核验和后续服务复用。
-- ------------------------------------------------------------
CREATE OR REPLACE VIEW v_course_enrollment_stats AS
SELECT
  c.id AS course_id,
  c.course_code,
  c.name AS course_name,
  c.category,
  c.semester,
  c.capacity,
  COUNT(e.id) AS enrolled_count,
  GREATEST(c.capacity - COUNT(e.id), 0) AS remaining_count
FROM course c
LEFT JOIN enrollment e
  ON e.course_id = c.id
 AND e.semester = c.semester
 AND e.status = 'NORMAL'
GROUP BY c.id, c.course_code, c.name, c.category, c.semester, c.capacity;

CREATE OR REPLACE VIEW v_student_academic_summary AS
SELECT
  s.id AS student_id,
  s.student_no,
  s.name,
  s.class_id,
  ci.class_name,
  COUNT(CASE WHEN e.score IS NOT NULL THEN 1 END) AS scored_count,
  COUNT(CASE WHEN e.score >= 60 THEN 1 END) AS passed_count,
  COUNT(CASE WHEN e.score < 60 THEN 1 END) AS failed_count,
  COALESCE(SUM(CASE WHEN e.score >= 60 THEN c.credits ELSE 0 END), 0) AS earned_credits,
  CASE
    WHEN COUNT(e.score) = 0 THEN NULL
    ELSE ROUND(SUM(
      CASE
        WHEN e.score >= 90 THEN 4.0
        WHEN e.score >= 85 THEN 3.7
        WHEN e.score >= 82 THEN 3.3
        WHEN e.score >= 78 THEN 3.0
        WHEN e.score >= 75 THEN 2.7
        WHEN e.score >= 72 THEN 2.3
        WHEN e.score >= 68 THEN 2.0
        WHEN e.score >= 64 THEN 1.5
        WHEN e.score >= 60 THEN 1.0
        ELSE 0.0
      END * c.credits
    ) / NULLIF(SUM(CASE WHEN e.score IS NOT NULL THEN c.credits ELSE 0 END), 0), 2)
  END AS gpa
FROM student s
LEFT JOIN class_info ci ON ci.id = s.class_id
LEFT JOIN enrollment e ON e.student_id = s.id AND e.status = 'NORMAL'
LEFT JOIN course c ON c.id = e.course_id
GROUP BY s.id, s.student_no, s.name, s.class_id, ci.class_name;

SET FOREIGN_KEY_CHECKS = 1;
