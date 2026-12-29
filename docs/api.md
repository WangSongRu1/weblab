# 接口文档（API）

## 1. 通用约定

- Base URL：同源部署时为空字符串；所有业务路径以 `/api` 开头。
- 请求格式：`Content-Type: application/json`。
- 鉴权：除 `POST /api/auth/login`、`GET /api/health` 与接口文档外，所有接口都需要 `Authorization: Bearer <token>`。
- 在线调试：启动后访问 `/swagger-ui.html`（Swagger UI）或 `/v3/api-docs`（OpenAPI JSON），共 28 组接口。
- 成功返回：

```json
{"code":200,"message":"ok","data":{}}
```

- 失败返回：

```json
{"code":409,"message":"课程容量已满","data":null}
```

| code | 含义 |
| --- | --- |
| 200 | 成功 |
| 400 | 参数或业务校验失败 |
| 401 | 未登录、Token 失效、账号禁用 |
| 403 | 角色或数据权限不足 |
| 404 | 资源不存在（含不存在的接口路径） |
| 409 | 唯一性、容量、选课或排课冲突 |
| 429 | 登录失败次数过多，账号临时锁定 |

分页返回：

```json
{"list":[],"total":60,"page":1,"size":10}
```

## 2. 认证

### 2.1 登录

`POST /api/auth/login`

```json
{"username":"admin","password":"admin123"}
```

返回 `token`、`role`、`realName`、`userId`、`refId`。学生/教师的 `refId` 为档案 ID，管理员为 `null`。

同一用户名连续失败 5 次（可配置 `LOGIN_MAX_FAILURES`）将锁定 5 分钟（`LOGIN_LOCK_MINUTES`），返回 `429`。

### 2.2 当前用户

`GET /api/auth/me`

每次请求都会重新检查账号状态；禁用账号后旧 Token 立即失效。

### 2.3 刷新 Token（滑动续期）

`POST /api/auth/refresh`，需携带当前有效 Token，返回与登录相同结构的新 Token。

前端 `api.js` 在 Token 剩余不足 15 分钟时自动调用，避免长时间演示中途掉线。

### 2.4 修改密码

`POST /api/auth/password`

```json
{"oldPassword":"123456","newPassword":"Edu2026abc"}
```

校验原密码；新密码 8~64 位且必须同时包含字母和数字，且不能与当前密码相同。成功返回 `{"code":200,"message":"密码修改成功"}`。

### 2.5 健康检查

`GET /api/health`（无需登录）

```json
{"code":200,"message":"ok","data":{"status":"UP","application":"eduadmin","time":"2026-12-29T21:21:18"}}
```

供 Docker `HEALTHCHECK` 与启动脚本探活使用。

## 3. 基础数据

| 方法 | 路径 | 说明 | 角色 |
| --- | --- | --- | --- |
| GET | `/api/students` | 学生分页搜索 | 登录用户 |
| POST | `/api/students` | 新增学生并创建账号 | ADMIN |
| PUT | `/api/students/{id}` | 修改学生 | ADMIN |
| DELETE | `/api/students/{id}` | 删除无选课记录学生 | ADMIN |
| GET | `/api/teachers` | 教师分页搜索 | 登录用户 |
| POST | `/api/teachers` | 新增教师并创建账号 | ADMIN |
| PUT | `/api/teachers/{id}` | 修改教师 | ADMIN |
| DELETE | `/api/teachers/{id}` | 删除无课程/班主任关联教师 | ADMIN |
| GET | `/api/classes` | 班级分页搜索 | 登录用户 |
| POST | `/api/classes` | 新增班级 | ADMIN |
| PUT | `/api/classes/{id}` | 修改班级 | ADMIN |
| DELETE | `/api/classes/{id}` | 删除无学生班级 | ADMIN |
| GET | `/api/courses` | 课程分页搜索，含名额 | 登录用户 |
| POST | `/api/courses` | 新增课程 | ADMIN |
| PUT | `/api/courses/{id}` | 修改课程 | ADMIN |
| DELETE | `/api/courses/{id}` | 删除无选课/排课课程 | ADMIN |

查询参数：`page`、`size`（最大 100）、`keyword`、`category`（`通识必修` / `学科基础` / `专业核心` / `专业选修` / `实践环节`）。

课程新增示例：

```json
{
  "courseCode":"CS101",
  "name":"数据结构",
  "teacherId":1,
  "credits":4,
  "hours":64,
  "capacity":60,
  "semester":"2026-2027-1",
  "status":"OPEN",
  "category":"专业核心"
}
```

## 4. 选课与成绩

### 4.1 选课记录分页

`GET /api/enrollments?page=1&size=10&studentId=1&courseId=2&keyword=李明&status=NORMAL`

- 学生只能查看本人记录；
- 教师必须指定本人承担的课程；
- 管理员可查询全部；
- `status` 可选，支持 `NORMAL` / `WITHDRAWN`；不传时返回全部状态，前端默认传 `NORMAL`，保证退选后列表、计数与学分即时更新；管理员可选「显示已退选记录」查看审计历史。

### 4.2 选课

`POST /api/enrollments`

```json
{"studentId":1,"courseId":6}
```

校验：课程开放、容量、重复选课、学分上限、时间冲突。退选后再次选课复用原记录 ID。

### 4.3 退选

`DELETE /api/enrollments/{id}`

仅学生本人或管理员可操作；已录入成绩不能退选。退选后状态变为 `WITHDRAWN`，记录保留。

### 4.4 录入/清空成绩

`PUT /api/enrollments/{id}/score`

```json
{"score":88.5}
```

清空成绩传 `{"score":null}`。教师只能修改本人课程成绩。

### 4.5 培养方案与按方案选课

`GET /api/curriculum/plans?studentId=1`

- 学生只能查看本人；教师/管理员需指定 `studentId`；
- 返回 `requiredCredits`、`earnedCredits`（已及格）、`selectedCredits`（含在读）、`completionRate` 与 `modules`；
- 每个模块含 `category`、`requiredCredits`、`earnedCredits`、`gapCredits`、`progress`、`status`（`COMPLETED` / `IN_PROGRESS` / `NOT_STARTED`）、`isRequired`、`candidates`（该模块下未选且有余量的开放课程）。

`GET /api/curriculum/suggestions?category=专业核心&studentId=1`

- 返回指定分类下按学分和余量排序的待选课程；
- 实际选课仍调用 `POST /api/enrollments`，复用容量、重复、时间冲突等全部校验。

## 5. 课表与排课

### 5.1 课表查询

`GET /api/schedule`

参数：`studentId`、`teacherId`、`courseId`，至少按角色确定查询范围。学生/教师默认查询本人课表。

### 5.2 手动排课

`POST /api/schedule`，仅 ADMIN。

```json
{
  "courseId":1,
  "weekday":1,
  "startSection":1,
  "endSection":2,
  "weekRange":"1-16",
  "classroom":"教 301"
}
```

冲突返回 `409`，`data` 为冲突数组，每项包含 `type`、`message`、`scheduleId`。

### 5.3 删除排课

`DELETE /api/schedule/{id}`，仅 ADMIN。

### 5.4 自动排课

`POST /api/schedule/auto?clear=false`，仅 ADMIN。

- `clear=false`：仅为没有课表的课程排课；
- `clear=true`：清空当前学期课表后重排，适合答辩演示。

返回 `algorithm`（`WEIGHTED_GREEDY_V2`）、`avgScore`、`assigned`、`failed`、`conflicts`。

`assigned` 每条包含：

```json
{
  "scheduleId": 63,
  "courseId": 1,
  "courseName": "高等数学 A(一)",
  "weekday": 1,
  "startSection": 1,
  "endSection": 2,
  "weekRange": "1-16",
  "classroom": "教 201",
  "score": 115,
  "reason": "周一 第1-2节 · 教 201（90 座 / 需 70 人）· 在 50 个候选组合中评分最高 115：上午黄金时段、教室容量贴合（90 座容纳 70 人）"
}
```

评分因子：时段偏好（上午 +6 / 下午 +4 / 晚课 -2）、同课程错天（-35）、教师当日负荷（每节 -2，封顶 -12；超 4 节再 -8）、班级当日超过 8 节（-8）、教室容量贴合（`round(12 × 需求 ÷ 容量)`）。

## 6. 统计与预警

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/stats/overview` | 学生、教师、课程、班级、有效选课、预警、平均 GPA、开放课程 |
| GET | `/api/stats/score-distribution` | 五档成绩分布 |
| GET | `/api/stats/course-popularity` | 课程选课热度 Top 10 |
| GET | `/api/students/warnings` | 学业预警名单 |

统计只计算当前学期 `NORMAL` 记录，退选记录不占名额、不影响 GPA。

## 7. 智慧教育创新

### 7.1 智能推荐

`GET /api/innovation/recommend?studentId=1`

学生只能查询本人；管理员/教师可指定学生。返回 Top 6：

```json
[
  {
    "courseId":9,
    "courseName":"深度学习",
    "courseCode":"AI203",
    "credits":3.5,
    "matchScore":93,
    "reasons":["当前学期开放选课，且剩余 40 个名额","3.5 学分，适合纳入本学期学习计划"],
    "algorithm":"RULE_BASED_V1"
  }
]
```

每次真实推荐会写入 `recommendation_log`。

### 7.2 学业画像

`GET /api/innovation/profile?studentId=1`

返回 GPA、已获学分、要求学分、四学期 GPA 趋势、五维知识结构雷达和算法版本。

### 7.3 学业助手（本地模型 + 离线降级）

`POST /api/innovation/advice`

```json
{"studentId":1,"question":"我下学期该选哪些课？"}
```

返回：

```json
{
  "answer":"结合余量、学分和培养计划，建议优先了解：深度学习（匹配 93%）……",
  "degraded":false,
  "engine":"OLLAMA:qwen2.5:0.5b",
  "studentId":1
}
```

生成流程：规则引擎先基于真实数据（GPA、学分、在修/不及格课程、推荐 Top3）得出确定性结论 → 本地 Ollama `qwen2.5:0.5b` 只负责润色语气 → 输出校验（长度、复读、标签）→ 失败或模型不可用时回退：

```json
{"answer":"……","degraded":true,"engine":"OFFLINE_RULE_ENGINE","studentId":1}
```

模型配置见 `application.yml` 的 `eduadmin.ai.*`（`AI_ENABLED`、`OLLAMA_BASE_URL`、`OLLAMA_MODEL`、`OLLAMA_TIMEOUT_SECONDS`）。

## 8. 角色权限矩阵

| 能力 | ADMIN | TEACHER | STUDENT |
| --- | --- | --- | --- |
| 基础数据维护 | 全部 | 只读 | 只读 |
| 选课/退选 | 可代操作 | 否 | 仅本人 |
| 成绩 | 全部 | 仅本人课程 | 只读 |
| 排课 | 全部 | 只读本人课表 | 只读本人课表 |
| 统计/预警 | 可查看 | 可查看 | 前端菜单不开放 |
| 推荐/画像 | 可指定学生 | 可指定学生 | 仅本人 |
