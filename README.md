# 智慧教务管理系统（EduAdmin）

面向「智慧教育」场景的线上教务管理与展示系统，期末综合项目。实现基础页面展示、场景要素增删改查、智能排课与选课闭环、学业预警，并集成智能推荐与 AI 学业建议等创新要素。

## 技术栈

| 层 | 技术 |
| --- | --- |
| 前端 | HTML5 + CSS3 + 原生 JavaScript（ES6+）、ECharts |
| 后端 | Java 17、Spring Boot 3.5、Spring MVC、MyBatis-Plus 3.5、JWT（jjwt）、BCrypt、Maven |
| 数据库 | MySQL 8.0+（当前在 MySQL 8.4 验证通过） |
| 部署 | 前端静态资源置于 `src/main/resources/static/`，与后端同源单服务启动，无需处理跨域 |

## 团队分工（5 人）

| 成员 | 职责 |
| --- | --- |
| F（前端） | 全部页面、设计系统、交互与前后端联调 |
| B1（后端一） | 工程底座、JWT 鉴权、数据库与师生/班级/课程 CRUD |
| B2（后端二） | 选课闭环、排课与三重冲突检测、成绩/GPA、统计与学业预警 |
| I（创新） | 智能选课推荐、学业画像、AI 学业助手（含离线降级） |
| P（展示） | 需求验收、接口与设计文档、演示动线、答辩 PPT 与问答库 |

> 完整开发策略、接口契约、表设计与排期见《教务系统_期末综合项目分工策略.md》。
> 每个人写的代码/文档应该放在哪个目录，见《文件结构说明.md》。

## 环境要求

- JDK 17 及以上（当前使用 JDK 21 验证）
- Maven 3.6+
- MySQL 8.0+（当前使用 MySQL 8.4.9 验证）
- 浏览器：Chrome / Edge 最新版

## 快速启动

### 1. 初始化数据库

```bash
mysql -u root -p < sql/schema.sql
mysql -u root -p < sql/data.sql
```

- `schema.sql`：建库建表（`user`、`teacher`、`class_info`、`student`、`course`、`enrollment`、`schedule`、`recommendation_log`），由 B1 唯一维护。
- `data.sql`：演示数据（与前端 `mock.js` 完全一致的确定性数据：1 管理员 + 16 教师 + 6 班级 + 60 学生 + 40 课程 + 300 条选课 + 57 条排课，含 1 条教师冲突与 2 名预警学生）；脚本开头会清空全部表，可反复执行实现一键重置。

> Windows 下若 `mysql` 客户端因中文路径报 `Failed to open file`，可先把 `sql/` 复制到英文路径再 `source`，或改用 cmd 的 `<` 重定向执行。

### 2. 配置数据库连接

`src/main/resources/application.yml` 默认连接 `localhost:3306/eduadmin`，账号密码默认 `root/root`，可用环境变量 `DB_USERNAME` / `DB_PASSWORD` 覆盖：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/eduadmin?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: ${DB_USERNAME:root}
    password: ${DB_PASSWORD:root}
```

- JWT：`eduadmin.jwt.secret`（可用环境变量 `JWT_SECRET` 覆盖）、`eduadmin.jwt.expiration`（默认 24 小时）。
- AI 功能若调用大模型 API，密钥只在此处或环境变量中配置，**不得写入前端代码或提交到 Git**；网络不可用时自动降级为本地规则建议。

### 3. 启动服务

```bash
mvn clean package -DskipTests
java -jar target/eduadmin-0.0.1-SNAPSHOT.jar
```

浏览器访问：`http://localhost:8080`（前端静态资源位于 `src/main/resources/static/`，由 Spring Boot 同源提供）。

### 4. 运行测试

```bash
mvn test
```

集成测试使用 H2 内存库（MySQL 兼容模式），不依赖本机 MySQL，覆盖登录/鉴权（401/403）与四类基础数据的增删改查、分页搜索、唯一性校验与删除保护。

## 演示账号

| 角色 | 用户名 | 密码 | 可用功能 |
| --- | --- | --- | --- |
| 管理员 | `admin` | `admin123` | 全部功能：基础数据 CRUD、选课、排课、统计、预警、创新模块 |
| 教师 | `teacher01` | `123456` | 查看课表、录入与修改成绩、查看预警名单 |
| 学生 | `student01` | `123456` | 选课/退选、查看课表与成绩、智能推荐与学业画像 |

> 密码在数据库中以 BCrypt 哈希存储，`data.sql` 已内置上述三个演示账号及全部师生账号（`teacher01`~`teacher16`、`student01`~`student60`，口令均为 `123456`）。

## 功能清单

- **页面展示**：登录页、角色首页/数据看板、基础数据管理页、课表页、成绩与预警页、智能助手页
- **数据管理**：学生、教师、课程、班级增删改查，支持分页与模糊搜索
- **特色功能**：智能排课与教师/班级/教室三重冲突检测；选课—退选—成绩闭环；学业预警
- **创新要素**：智能选课推荐（含可解释理由）、学业画像、自然语言学业建议（离线规则降级）

## 接口约定

统一前缀 `/api`，统一返回体 `{"code": 200, "message": "ok", "data": ...}`；错误码 `400 参数错误 / 401 未登录 / 403 无权限 / 409 业务冲突 / 500 服务器异常`。

主要接口分组：`/api/auth`、`/api/students`、`/api/teachers`、`/api/classes`、`/api/courses`、`/api/enrollments`、`/api/schedule`、`/api/stats`、`/api/innovation`。详细请求与响应示例见 `docs/api.md`。

**当前后端进度**：

- 已实现（B1）：`/api/auth`（登录、当前用户）、`/api/students`、`/api/teachers`、`/api/classes`、`/api/courses`（分页 + 模糊查询 + 新增/修改/删除，写操作仅管理员），含统一返回体、全局异常处理、JWT 登录拦截与 `@RequireRole` 角色校验。
- 待实现：`/api/enrollments`、`/api/schedule`、`/api/stats`、`/api/students/warnings`（B2），`/api/innovation/*`（I）。
- 前端 `src/main/resources/static/js/api.js` 目前仍为 `USE_MOCK: true`；待 B2/I 接口全部就绪后再统一切换为 `false`（切换方式见 `docs/frontend-guide.md`）。

## 常见问题

| 问题 | 处理 |
| --- | --- |
| 启动报数据库连接失败 | 检查 MySQL 是否运行、`application.yml` 账号密码与 `eduadmin` 库是否存在 |
| 页面能打开但数据为空 | 确认已执行 `sql/data.sql` |
| 登录提示 401 | 检查 Token 是否过期或账号密码是否与 `data.sql` 一致 |
| 大模型建议不可用 | 属预期降级行为，本地规则推荐仍可正常演示；检查网络及后端密钥配置 |
| 演示数据被评委改乱 | 重新执行 `sql/data.sql` 一键恢复初始状态 |
| `mysql` 执行脚本报 `Failed to open file` | 中文路径导致，把脚本复制到英文路径再执行，或改用 cmd 的 `<` 重定向 |
