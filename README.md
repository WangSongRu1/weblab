# 智慧教务管理系统（EduAdmin）

面向「智慧教育」场景的线上教务管理与展示系统，期末综合项目。实现基础页面展示、场景要素增删改查、智能排课与选课闭环、学业预警，并集成智能推荐与 AI 学业建议等创新要素。

## 技术栈

| 层 | 技术 |
| --- | --- |
| 前端 | HTML5 + CSS3 + 原生 JavaScript（ES6+）、ECharts |
| 后端 | Java 8/17、Spring Boot 2.7/3.x、Spring MVC、MyBatis-Plus、JWT、Maven |
| 数据库 | MySQL 8.0 |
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

- JDK 8 或 17（与 Spring Boot 版本对应）
- Maven 3.6+
- MySQL 8.0
- 浏览器：Chrome / Edge 最新版

## 快速启动

### 1. 初始化数据库

```bash
mysql -u root -p < sql/schema.sql
mysql -u root -p < sql/data.sql
```

- `schema.sql`：建库建表（`user`、`student`、`teacher`、`class_info`、`course`、`enrollment`、`schedule`，可选 `recommendation_log`），由 B1 唯一维护。
- `data.sql`：演示数据（当前版本由前端 `mock.js` 提供：60 名学生、16 名教师、40 门课程、6 个班级，含 1 条排课冲突与 2 名预警学生；数据确定性生成，刷新不变）。后端落地后由 B1 同步为等价 SQL。

### 2. 配置数据库连接

编辑 `src/main/resources/application.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/eduadmin?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
    username: root
    password: 你的MySQL密码
```

> AI 功能若调用大模型 API，密钥只在此处或环境变量中配置，**不得写入前端代码或提交到 Git**；网络不可用时自动降级为本地规则建议。

### 3. 启动服务

```bash
mvn clean package -DskipTests
java -jar target/eduadmin-0.0.1-SNAPSHOT.jar
```

浏览器访问：`http://localhost:8080`

## 演示账号

| 角色 | 用户名 | 密码 | 可用功能 |
| --- | --- | --- | --- |
| 管理员 | `admin` | `admin123` | 全部功能：基础数据 CRUD、选课、排课、统计、预警、创新模块 |
| 教师 | `teacher01` | `123456` | 查看课表、录入与修改成绩、查看预警名单 |
| 学生 | `student01` | `123456` | 选课/退选、查看课表与成绩、智能推荐与学业画像 |

> 密码在数据库中以 BCrypt 哈希存储；若初始化脚本未提供上述账号，请由 B1 在 `data.sql` 中补齐。

## 功能清单

- **页面展示**：登录页、角色首页/数据看板、基础数据管理页、课表页、成绩与预警页、智能助手页
- **数据管理**：学生、教师、课程、班级增删改查，支持分页与模糊搜索
- **特色功能**：智能排课与教师/班级/教室三重冲突检测；选课—退选—成绩闭环；学业预警
- **创新要素**：智能选课推荐（含可解释理由）、学业画像、自然语言学业建议（离线规则降级）

## 接口约定

统一前缀 `/api`，统一返回体 `{"code": 200, "message": "ok", "data": ...}`；错误码 `400 参数错误 / 401 未登录 / 403 无权限 / 409 业务冲突 / 500 服务器异常`。

主要接口分组：`/api/auth`、`/api/students`、`/api/teachers`、`/api/classes`、`/api/courses`、`/api/enrollments`、`/api/schedule`、`/api/stats`、`/api/innovation`。详细请求与响应示例见 `docs/api.md`。

## 常见问题

| 问题 | 处理 |
| --- | --- |
| 启动报数据库连接失败 | 检查 MySQL 是否运行、`application.yml` 账号密码与 `eduadmin` 库是否存在 |
| 页面能打开但数据为空 | 确认已执行 `sql/data.sql` |
| 登录提示 401 | 检查 Token 是否过期或账号密码是否与 `data.sql` 一致 |
| 大模型建议不可用 | 属预期降级行为，本地规则推荐仍可正常演示；检查网络及后端密钥配置 |
| 演示数据被评委改乱 | 重新执行 `sql/data.sql` 一键恢复初始状态 |
