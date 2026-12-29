# 前端接入与联调说明

## 1. 当前模式

`src/main/resources/static/js/api.js` 默认：

```js
USE_MOCK: false
```

前端请求同源 `/api/**`，由 Spring Boot 同时提供静态页面和 REST 接口。`mock.js` 只保留为纯静态演示备份，不参与正式运行。

## 2. 请求路径

页面中统一写业务路径，`api.js` 自动补全 `/api`：

```js
API.get('/students', { params: { page: 1, size: 10 } });
API.post('/enrollments', { studentId: 1, courseId: 6 });
API.put('/enrollments/12/score', { score: 88 });
API.del('/schedule/3');
```

实际请求分别为 `/api/students`、`/api/enrollments` 等。

## 3. 登录状态

登录成功后保存：

- `eduadmin_token`：JWT；
- `eduadmin_user`：`userId`、`refId`、`role`、`realName`、`username`。

后续请求自动携带 `Authorization: Bearer <token>`。401 会清空登录状态并跳回登录页；400/403/409/500 会显示后端业务信息。

## 4. 角色与菜单

| 角色 | 菜单 |
| --- | --- |
| ADMIN | 看板、学生、教师、课程、班级、选课成绩、排课、预警、创新 |
| TEACHER | 看板、选课成绩、课表、预警 |
| STUDENT | 看板、选课成绩、课表、创新 |

前端菜单隐藏只是展示层控制，后端仍执行数据权限校验。

## 5. 真实联调结果

已使用完整演示数据验证：

- 管理员：看板、学生、班级、选课成绩、排课、预警正常；
- 学生：看板、选课、个人课表正常；
- 创新 iframe：GPA 3.84、14.5 学分、6 条推荐正常；
- 页面无 JavaScript 异常；
- 推荐、画像、建议均返回真实后端数据。

## 6. 演示账号

- 管理员：`admin / admin123`
- 教师：`teacher01 / 123456`
- 学生：`student01 / 123456`

## 7. 调试提示

**页面提示网络异常**

检查后端是否启动、端口是否为 8080、浏览器访问地址是否正确。

**登录成功但接口 401**

Token 可能过期，或账号被禁用。重新登录或检查 `user.status`。

**教师看不到课程**

教师成绩页按 `course.teacher_id = user.refId` 过滤，请确认账号已关联教师档案。

**创新页 iframe 内容不在主页面文本中**

创新页通过 `innovation.html` iframe 集成，调试时应检查 iframe 的内容文档。

**临时纯静态演示**

可将 `USE_MOCK` 改为 `true`，但正式答辩必须改回 `false`，以证明数据真正落库。
