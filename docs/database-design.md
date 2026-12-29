# 数据库设计说明

## 1. 设计目标

数据库围绕“账号、档案、教学资源、选课成绩、排课、智能推荐”进行分层设计，满足：

1. 三类角色登录与数据隔离；
2. 学生、教师、班级、课程完整 CRUD；
3. 选课、退选、重新选课与成绩闭环；
4. 排课冲突检测与学业统计；
5. 推荐结果留痕和后续效果分析。

MySQL 8.0，InnoDB，utf8mb4。结构唯一来源为 `sql/schema.sql`，演示数据来源为 `sql/data.sql`。

## 2. 实体关系

```mermaid
erDiagram
    USER ||--o| TEACHER : associates
    USER ||--o| STUDENT : associates
    TEACHER ||--o{ COURSE : teaches
    CLASS_INFO ||--o{ STUDENT : contains
    TEACHER ||--o{ CLASS_INFO : heads
    STUDENT ||--o{ ENROLLMENT : selects
    COURSE ||--o{ ENROLLMENT : selected_by
    COURSE ||--o{ SCHEDULE : scheduled_as
    STUDENT ||--o{ RECOMMENDATION_LOG : receives
    COURSE ||--o{ RECOMMENDATION_LOG : recommended
```

## 3. 表结构

### 3.1 `user` 登录账号

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| username | VARCHAR(50) | 登录名，唯一 |
| password_hash | VARCHAR(100) | BCrypt 哈希 |
| role | VARCHAR(20) | ADMIN / TEACHER / STUDENT |
| real_name | VARCHAR(50) | 姓名 |
| status | VARCHAR(20) | ACTIVE / DISABLED |
| created_at | DATETIME | 创建时间 |

账号与业务档案分离，避免学生、教师表重复维护密码。

### 3.2 `teacher` 教师

核心字段：`id`、`user_id`、`teacher_no`、`name`、`title`、`department`。

约束：工号唯一；`user_id` 唯一且可为空；关联账号删除时置空。

### 3.3 `class_info` 班级

核心字段：`id`、`class_name`、`major`、`grade`、`head_teacher_id`。

约束：班级名唯一；班主任必须指向真实教师。

### 3.4 `student` 学生

核心字段：`id`、`user_id`、`student_no`、`name`、`gender`、`class_id`、`major`、`grade`、`phone`。

约束：学号唯一；`user_id` 唯一且可为空；班级必须存在。

### 3.5 `course` 课程

核心字段：`id`、`course_code`、`name`、`teacher_id`、`credits`、`hours`、`capacity`、`semester`、`status`、`category`。

约束：

- 课程代码唯一；
- 学分 `0~20`，学时非负，容量大于 0；
- 状态为 `OPEN` 或 `CLOSED`；
- 分类为 `通识必修`、`学科基础`、`专业核心`、`专业选修`、`实践环节` 之一（对应培养方案五大模块）；
- 学期示例：`2026-2027-1`。

### 3.6 `enrollment` 选课与成绩

核心字段：`id`、`student_id`、`course_id`、`semester`、`score`、`enroll_time`、`status`。

约束：

- 同一学生在同一学期对同一课程只有一条记录；
- 成绩 `NULL` 或 `0~100`；
- 状态为 `NORMAL` 或 `WITHDRAWN`；
- 学生、课程外键保证引用完整。

业务语义：

- `NULL`：尚未录入成绩；
- `0`：真实零分；
- `WITHDRAWN`：已退选，不占名额、不计入学分和课表；
- 重新选课复用原记录，状态改回 `NORMAL` 并清空成绩。

### 3.7 `schedule` 排课

核心字段：`id`、`course_id`、`weekday`、`start_section`、`end_section`、`week_range`、`classroom`。

约束：

- 星期 `1~7`；
- 节次 `1~12`，结束节次不小于开始节次；
- 周次表达式非空，支持 `1-16`、`1-8,10-16`、`1,3,5-7`。

教师冲突通过 `course.teacher_id` 判断；班级冲突通过该课程有效选课学生所属班级判断；教室冲突通过教室名、星期、节次和周次判断。

### 3.8 `recommendation_log` 推荐记录

核心字段：`id`、`student_id`、`course_id`、`algorithm_type`、`match_score`、`reason`、`created_at`。

约束：算法类型为 `RULE` 或 `LLM`；匹配分 `0~100`；学生和课程外键。

当前推荐接口每次生成结果都会写记录，便于后续统计推荐曝光、点击和选课转化。

### 3.9 `curriculum_plan` 培养方案模块

核心字段：`id`、`category`、`required_credits`、`min_courses`、`is_required`、`description`、`sort_order`。

约束：`category` 唯一且与 `course.category` 对应；`required_credits >= 0`。

演示数据五大模块合计 160 学分：通识必修 38、学科基础 36、专业核心 40、专业选修 30、实践环节 16。学生按培养方案选课时，系统按模块计算已修（及格）学分、在读已选学分、缺口学分与完成率，并给出该模块下未选且有余额的候选课程。

## 4. 索引设计

| 表 | 索引 | 目的 |
| --- | --- | --- |
| user | `uk_user_username` | 登录查询 |
| teacher | `uk_teacher_no`、`uk_teacher_user_id` | 工号与账号关联 |
| student | `uk_student_no`、`idx_student_class_grade` | 学号、班级年级查询 |
| course | `idx_course_teacher_semester_status`、`idx_course_semester_status`、`idx_course_category` | 教师课程、学期与分类筛选 |
| enrollment | `uk_enrollment_student_course` | 防重复选课 |
| enrollment | `idx_enrollment_course_semester_status` | 容量统计 |
| enrollment | `idx_enrollment_student_semester_status` | 学生课表与学分统计 |
| enrollment | `idx_enrollment_score` | 成绩分布 |
| schedule | `idx_schedule_time_slot`、`idx_schedule_classroom_slot` | 冲突检测 |
| recommendation_log | `idx_recommendation_student_created` | 推荐历史查询 |

## 5. 统计视图

### 5.1 `v_course_enrollment_stats`

按课程和学期统计 `NORMAL` 选课人数与剩余名额，排除退选记录。

### 5.2 `v_student_academic_summary`

统计学生已出分课程数、通过/不及格门数、已获学分和 GPA。GPA 使用与 Java `GradeCalculator` 一致的映射表。

## 6. GPA 与预警口径

| 分数 | 绩点 |
| --- | --- |
| 90~100 | 4.0 |
| 85~89 | 3.7 |
| 82~84 | 3.3 |
| 78~81 | 3.0 |
| 75~77 | 2.7 |
| 72~74 | 2.3 |
| 68~71 | 2.0 |
| 64~67 | 1.5 |
| 60~63 | 1.0 |
| 0~59 | 0 |

GPA = Σ(绩点 × 学分) / Σ已出分课程学分。

预警规则：

- 不及格课程不少于 2 门：`HIGH`；
- 否则 GPA 低于 2.0：`MEDIUM`；
- 无成绩不按 GPA 0 处理。

## 7. 演示数据与核验

完整数据规模：77 个账号、16 教师、6 班级、60 学生、40 课程、300 选课、57 排课、6 推荐。

关键核验结果：

- 有效选课 298 条，退选 2 条；
- 预警学生 2 人；
- `student01` GPA 3.84，已获学分 14.5；
- 两个视图分别返回 40 行课程统计和 60 行学生统计。

## 8. 后续扩展建议

1. 新增 `classroom` 表，将教室从字符串升级为独立资源；
2. 新增 `semester` 和 `enrollment_period`，支持学期切换与选课开放时间；
3. 新增 `warning_follow_up`，记录预警通知、谈话和处理结果；
4. 新增 `recommendation_feedback`，记录学生反馈与推荐转化；
5. 新增 `operation_log`，记录管理员关键操作；
6. 对 `schema.sql` 的任何修改必须同步 `schema-h2.sql`，并重新运行完整测试。
