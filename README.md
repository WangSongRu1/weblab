# 智慧教务管理系统（EduAdmin）

面向「智慧教育」场景的 B/S 教务管理系统。项目围绕“学生—教师—课程—班级—选课—排课—成绩”形成业务闭环，并通过数据看板、学业预警、智能推荐和学业画像体现智慧教育特色。

## 一、项目演示思路

本项目不是若干孤立的 CRUD 页面，而是用一条完整业务链路覆盖期末考核要求：

> **管理员维护基础数据 → 学生选课/退选 → 系统安排课表 → 教师录入成绩 → 自动统计 GPA 与预警 → 智能模块给出可解释建议。**

演示主线：

1. **数据底座**：学生、教师、班级、课程落库，支持分页、搜索、新增、修改、删除。
2. **教务闭环**：选课校验课程状态、容量、重复选课、学分上限和时间冲突；退选保留记录并释放名额。
3. **排课特色**：按星期、节次、周次和教室排课，检测教师、班级、教室三重冲突。
4. **结果分析**：成绩录入后生成成绩分布、课程热度、平均 GPA 和学业预警。
5. **智慧教育**：根据课程与成绩生成可解释推荐、学业画像和离线学业建议。

当前版本已完成真实前后端联调，`api.js` 默认 `USE_MOCK: false`，页面不再依赖浏览器 Mock 数据。

## 二、团队分工

| 成员 | 职责 |
| --- | --- |
| F（前端） | 页面、样式、交互、统一请求封装与联调 |
| B1（后端一） | 工程底座、JWT、数据库、师生/班级/课程 CRUD、账号管理 |
| B2（后端二） | 选课、退选、成绩、排课、统计和学业预警 |
| I（创新） | 智能推荐、学业画像、离线学业助手、推荐记录 |
| P（展示） | 验收、接口与设计文档、演示脚本、PPT 和问答 |

完整策略见《教务系统_期末综合项目分工策略.md》，文件归属见《文件结构说明.md》。

## 三、技术栈

| 层 | 技术 |
| --- | --- |
| 前端 | HTML5 + CSS3 + 原生 JavaScript、ECharts |
| 后端 | Java 17、Spring Boot 3.5、Spring MVC、MyBatis-Plus 3.5、JWT、BCrypt、Maven |
| 数据库 | MySQL 8.0+，InnoDB，utf8mb4 |
| 测试 | JUnit 5、Spring Boot Test、H2 MySQL 兼容模式 |
| 智能 | 本地 Ollama（qwen2.5:0.5b）+ 离线规则引擎自动降级 |
| 工程化 | springdoc-openapi（Swagger UI）、Docker Compose、启动脚本 |
| 部署 | 前端资源位于 `src/main/resources/static/`，与后端同源单服务启动 |

## 四、数据库设计

### 4.1 表关系

```mermaid
erDiagram
    USER ||--o| TEACHER : "user_id"
    USER ||--o| STUDENT : "user_id"
    TEACHER ||--o{ COURSE : "teacher_id"
    CLASS_INFO ||--o{ STUDENT : "class_id"
    TEACHER ||--o{ CLASS_INFO : "head_teacher_id"
    STUDENT ||--o{ ENROLLMENT : "student_id"
    COURSE ||--o{ ENROLLMENT : "course_id"
    COURSE ||--o{ SCHEDULE : "course_id"
    STUDENT ||--o{ RECOMMENDATION_LOG : "student_id"
    COURSE ||--o{ RECOMMENDATION_LOG : "course_id"
    CURRICULUM_PLAN ||--o{ COURSE : "category"
```

### 4.2 数据表

| 表名 | 含义 | 关键说明 |
| --- | --- | --- |
| `user` | 登录账号 | 账号与档案分离，密码仅存 BCrypt 哈希 |
| `teacher` | 教师档案 | 工号唯一，可关联登录账号 |
| `class_info` | 班级 | 保存专业、年级、班主任 |
| `student` | 学生档案 | 学号唯一，关联班级与登录账号 |
| `course` | 课程 | 一行代表某学期开设的一门课程，含 `category` 课程分类 |
| `curriculum_plan` | 培养方案模块 | 定义五大分类的要求学分、必修/选修与建议门数，合计 160 学分 |
| `enrollment` | 选课与成绩 | `NULL` 为未出分，`WITHDRAWN` 为已退选 |
| `schedule` | 排课 | 支持复杂周次表达式 |
| `recommendation_log` | 推荐记录 | 保存算法、匹配分和可解释理由 |

### 4.3 关键规则

- **有效选课**：`status='NORMAL'` 且学期与课程学期一致；退选记录不占名额、不计入学分与课表。
- **重新选课**：复用原 `WITHDRAWN` 记录，改回 `NORMAL`，更新选课时间并清空旧成绩。
- **GPA**：按学分加权平均；90 分对应 4.0，60 分对应 1.0；无成绩返回 `NULL`。
- **学业预警**：不及格不少于 2 门为 `HIGH`；否则 GPA 低于 2.0 为 `MEDIUM`。
- **培养方案**：课程按「通识必修 / 学科基础 / 专业核心 / 专业选修 / 实践环节」分类，按模块计算已修学分、缺口与进度，支持按方案补齐学分选课。
- **推荐记录**：真实推荐接口写入 `recommendation_log`，便于解释与复盘。
- **学业助手**：先由规则引擎基于真实数据得出结论，再交给本地 qwen2.5:0.5b 润色；模型不可用或输出异常时自动回退离线规则答案。
- **账号安全**：新增师生自动创建同名账号；禁用账号后旧 Token 立即失效；登录连续失败 5 次锁定 5 分钟；修改密码需校验原密码且新密码至少 8 位含字母和数字；Token 剩余不足 15 分钟自动续期。

两个统计视图：

- `v_course_enrollment_stats`：按学期统计有效选课人数与剩余名额。
- `v_student_academic_summary`：统计学生学分、不及格门数与 GPA。

详细字段、索引和约束见 [docs/database-design.md](docs/database-design.md)。

### 4.4 演示数据

`sql/data.sql` 提供确定性演示数据：

- 1 管理员、16 教师、60 学生、6 班级；
- 40 门课程、300 条选课记录（298 条有效、2 条退选）；
- 57 条排课、6 条推荐记录；
- 保留 1 条教师排课冲突和 2 名预警学生；
- `student01` GPA 为 3.84。

## 五、环境与启动

### 5.1 环境要求

- JDK 17（推荐），Maven 3.6+
- MySQL 8.0.16+
- Chrome / Edge 最新版

`pom.xml` 已配置 Lombok 注解处理路径，正常执行 `mvn clean test` 即可，无需额外 JVM 参数。

### 5.2 初始化数据库

```bash
mysql -u root -p < sql/schema.sql
mysql -u root -p < sql/data.sql
```

注意：`schema.sql` 会删除同名演示表，`data.sql` 会清空演示数据，只用于初始化或重置演示环境。

### 5.3 配置连接

默认连接 `localhost:3306/eduadmin`，账号密码默认 `root/root`。可通过环境变量覆盖：

```yaml
spring:
  datasource:
    username: ${DB_USERNAME:root}
    password: ${DB_PASSWORD:root}

eduadmin:
  current-semester: ${CURRENT_SEMESTER:2026-2027-1}
  account:
    default-password: ${DEFAULT_ACCOUNT_PASSWORD:123456}
```

JWT 密钥通过 `JWT_SECRET` 配置。任何未来的大模型密钥都只能放在后端环境变量中，不得提交到 Git。

### 5.4 启动与测试

```bash
mvn clean package -DskipTests
java -jar target/eduadmin-0.0.1-SNAPSHOT.jar
```

也可以直接用脚本（缺 JAR 会自动打包，默认 DB 密码 `123456`）：

```bash
scripts\start.bat          # Windows
scripts/start.sh 8080      # Git Bash / macOS / Linux
```

访问：<http://localhost:8080>

| 地址 | 说明 |
| --- | --- |
| <http://localhost:8080> | 系统首页 |
| <http://localhost:8080/swagger-ui.html> | Swagger 接口文档（28 组接口，可 Authorize 后直接调试） |
| <http://localhost:8080/v3/api-docs> | OpenAPI JSON |
| <http://localhost:8080/api/health> | 健康检查（Docker / 脚本探活用） |

### 5.5 本地大模型（可选，不装也能跑）

学业助手默认会尝试调用本机 Ollama 的 `qwen2.5:0.5b`（约 0.4GB，4GB 显存即可）：

```bash
ollama pull qwen2.5:0.5b
ollama serve
```

可用环境变量调整：`AI_ENABLED`（默认 true）、`OLLAMA_BASE_URL`（默认 `http://localhost:11434`）、`OLLAMA_MODEL`（默认 `qwen2.5:0.5b`）、`OLLAMA_TIMEOUT_SECONDS`（默认 25）。未启动 Ollama 或超时时自动回退离线规则引擎，页面会标注当前引擎。

### 5.6 Docker Compose 一键启动

```bash
docker compose up -d --build      # 首次自动建库、灌演示数据并启动应用
docker compose logs -f app
docker compose down               # 停止（数据卷保留）；加 -v 清空数据库重新初始化
```

容器内 MySQL 为 `mysql:8.0`，应用通过 `host.docker.internal:11434` 访问宿主机 Ollama。

```bash
mvn clean test
```

测试使用 H2 内存库，不依赖本机 MySQL，覆盖认证、CRUD、选课退选、成绩、排课、统计、预警与创新接口。

## 六、演示账号

| 角色 | 用户名 | 密码 | 功能 |
| --- | --- | --- | --- |
| 管理员 | `admin` | `admin123` | 基础数据、选课、排课、统计、预警、创新 |
| 教师 | `teacher01` | `123456` | 本人课表、本人课程成绩、预警名单 |
| 学生 | `student01` | `123456` | 本人选课、课表、成绩、推荐与画像 |

`teacher01~teacher16`、`student01~student60` 均可使用，密码统一为 `123456`。新增师生时，账号名为工号/学号，初始密码由 `eduadmin.account.default-password` 控制。

## 七、功能清单

### 7.1 基础数据

- 学生、教师、班级、课程增删改查；
- 分页、多字段模糊搜索；
- 唯一性校验、删除保护；
- 新增师生同步创建账号，删除档案同步删除账号。

### 7.2 选课与成绩

- 学生选课、退选、查看本人记录；
- 课程按五大分类展示与筛选，并提供「按培养方案选课」视图：模块学分进度、缺口提示、按方案补齐学分一键选课；
- 课程状态、容量、重复选课、学分上限、时间冲突校验；
- 退选保留历史，重新选课复用原记录；退选后页面即时刷新名单、计数、学分与课表；
- 教师仅能录入本人课程成绩，支持修改和清空；
- 空成绩不参与 GPA 计算。

### 7.3 课表与排课

- 学生/教师个人课表，管理员全校课表；
- 课表按 1-2、3-4、5-6、7-8、9-10、11-12 六个连堂时段合并为整块，一节课不再拆成两段；同一时段多门课并列展示（超过 3 门可点击展开），网格与「课程时间表」整合在同一卡片内；
- 色块与时间表均展示课程名称、节次、具体起止时间、周次、教室与教师；
- 手动排课、自动排课、清空当前学期并重排；
- **加权评分自动排课（V2）**：课程按约束紧度排序，候选时段按「时段偏好 / 同课程错天 / 教师日负荷 / 班级日负荷 / 教室容量贴合」五项因子打分取最优，每条结果带 `score` 与可读 `reason`，并给出平均分；
- 教师、班级、教室三重冲突检测；
- 支持 `1-16`、`1-8,10-16` 等周次表达式。

### 7.4 统计与预警

- 学生、教师、课程、班级数量；
- 平均 GPA、课程热度、成绩分布；
- 预警名单、风险等级和原因；
- 统计统一过滤退选记录并限定当前学期。

### 7.5 智慧教育创新

- Top 6 智能选课推荐；
- 匹配分与可解释理由；
- 学分进度、GPA 趋势、知识结构雷达；
- 学业助手：**本地 Ollama qwen2.5:0.5b** 润色 + 离线规则引擎兜底（`engine` / `degraded` 可观测）；
- 推荐结果写入数据库，支持后续效果分析。

## 八、8 分钟演示动线

| 时间 | 场景 | 讲解重点 |
| --- | --- | --- |
| 0:00–0:40 | 登录与看板 | 三种角色、真实数据库指标 |
| 0:40–2:00 | 基础数据 | 搜索、新增班级、唯一性与删除保护 |
| 2:00–3:20 | 学生选课 | 正常选课、重复/容量/时间冲突 |
| 3:20–4:50 | 排课 | 个人课表、三重冲突、清空并重排 |
| 4:50–6:00 | 成绩与预警 | 录入/清空成绩、预警原因 |
| 6:00–7:10 | 创新模块 | 推荐理由、画像、离线建议 |
| 7:10–8:00 | 总结 | 数据库、架构、考核点与扩展规划 |

详细话术和兜底方案见 [docs/demo-script.md](docs/demo-script.md)。

## 九、文档与当前进度

- 演进历程与总体设计逻辑（展示用）：[docs/project-evolution.md](docs/project-evolution.md)
- 接口清单：[docs/api.md](docs/api.md)
- 数据库设计：[docs/database-design.md](docs/database-design.md)
- 前端接入：[docs/frontend-guide.md](docs/frontend-guide.md)
- 演示脚本：[docs/demo-script.md](docs/demo-script.md)

当前已完成：

- 真实 Spring Boot 后端与 9 张业务表（含培养方案模块表）；
- 登录、JWT 续期、角色校验、账号状态实时校验、登录失败锁定、修改密码；
- 五类基础数据 CRUD；
- 选课、退选、重新选课、成绩、加权评分自动排课、统计、预警；
- 课程分类与按培养方案选课（进度、缺口、一键补齐）；
- 推荐、画像、本地大模型学业助手（含离线降级）；
- 前端默认连接真实后端，全局动效与课表连堂整块展示；
- OpenAPI 文档、Docker Compose、启动脚本；
- 27 项自动化测试；
- 完整演示数据下管理员、教师、学生主要页面联调。

后续可扩展：教室独立管理、学期管理、选课开放周期、预警跟进、推荐反馈、导入导出、操作日志和答辩物料。

## 十、常见问题

| 问题 | 处理 |
| --- | --- |
| 数据库连接失败 | 检查 MySQL、账号密码和 `eduadmin` 库 |
| 页面数据为空 | 确认已执行 `sql/data.sql` |
| 登录返回 401 | 检查密码、Token 和账号是否被禁用 |
| 新增师生无法登录 | 账号名为学号/工号，初始密码默认 `123456` |
| 自动排课无结果 | 点击“清空并重排”，或先删除已有课表 |
| 学业助手显示“离线规则引擎” | 本机未启动 Ollama 或模型未拉取，执行 `ollama pull qwen2.5:0.5b` 后自动切换 |
| 登录提示“失败次数过多” | 连续失败 5 次会锁定 5 分钟，等待或重启服务重置内存计数 |
| 推荐结果为空 | 检查当前学期是否还有未选且有余量的开放课程 |
| 演示数据被改乱 | 重新执行 `sql/data.sql` 重置 |
