# 接口文档（API）

## 1. 通用约定

- Base URL：同源部署时为空字符串；所有业务路径以 `/api` 开头。
- 请求格式：`Content-Type: application/json`。
- 鉴权：除 `POST /api/auth/login` 外，所有接口都需要 `Authorization: Bearer <token>`。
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
| 404 | 资源不存在 |
| 409 | 唯一性、容量、选课或排课冲突 |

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

### 2.2 当前用户

`GET /api/auth/me`

每次请求都会重新检查账号状态；禁用账号后旧 Token 立即失效。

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

查询参数：`page`、`size`（最大 100）、`keyword`。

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
  "status":"OPEN"
}
```

## 4. 选课与成绩

### 4.1 选课记录分页

`GET /api/enrollments?page=1&size=10&studentId=1&courseId=2&keyword=李明`

- 学生只能查看本人记录；
- 教师必须指定本人承担的课程；
- 管理员可查询全部；
- 列表包含 `NORMAL` 和 `WITHDRAWN`，可据此展示退选历史。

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

返回 `assigned`、`failed`、`conflicts`。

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

### 7.3 离线学业助手

`POST /api/innovation/advice`

```json
{"studentId":1,"question":"我下学期该选哪些课？"}
```

返回：

```json
{
  "answer":"结合余量、学分和培养计划，建议优先了解……",
  "degraded":true,
  "engine":"OFFLINE_RULE_ENGINE",
  "studentId":1
}
```

当前版本明确使用离线规则引擎，不依赖外部大模型，保证断网可演示。

## 8. 角色权限矩阵

| 能力 | ADMIN | TEACHER | STUDENT |
| --- | --- | --- | --- |
| 基础数据维护 | 全部 | 只读 | 只读 |
| 选课/退选 | 可代操作 | 否 | 仅本人 |
| 成绩 | 全部 | 仅本人课程 | 只读 |
| 排课 | 全部 | 只读本人课表 | 只读本人课表 |
| 统计/预警 | 可查看 | 可查看 | 前端菜单不开放 |
| 推荐/画像 | 可指定学生 | 可指定学生 | 仅本人 |
