# 前端接入说明（F 提供，I / B1 / B2 联调用）

> 本文档面向创新岗（I）与后端联调，说明前端公共件的使用方式。
> 前端为原生 HTML/CSS/JS（ES6+），无 Vue/React；ECharts 已本地化（`js/echarts.min.js`），断网可演示。

## 一、目录与文件所有权

```
static/
├── index.html        登录页 [F]
├── main.html         主框架（侧边栏 + hash 路由）[F]
├── innovation.html   智能创新页 [I 主导，F 集成入口]
├── css/style.css     全站设计系统（唯一样式入口）[F]
└── js/
    ├── echarts.min.js  本地化图表库
    ├── mock.js         Mock 数据与接口处理器（联调后置 false 即不加载）
    ├── api.js          统一请求封装 [F]
    ├── auth.js         登录 / 角色菜单 / 路由 [F]
    ├── dashboard.js    看板 [F]
    ├── baseData.js     四类 CRUD 通用页 [F]
    ├── enrollment.js   选课与成绩 [F]
    ├── schedule.js     课表与排课 [F]
    ├── warning.js      学业预警 [F]
    └── innovation.js   创新页逻辑 [I]
```

## 二、api.js 调用规范（I 必看）

统一返回体 `{ code, message, data }`；非 200 码自动 Toast 并抛出异常，业务侧只需 `try/catch`。

```js
// 查询（GET 参数走 params）
const data = await API.get('/innovation/recommend', { params: { studentId: 1 } });

// 提交（POST/PUT 参数走 body）
await API.post('/innovation/advice', { question: '...', studentId: 1 });
await API.put('/enrollments/12/score', { score: 91 });
await API.del('/enrollments/12');

// 需要 409 详情（如排课冲突列表）时：
try { await API.post('/schedule', body); }
catch (err) { if (err.code === 409 && Array.isArray(err.data)) { /* err.data 为冲突数组 */ } }
```

- Token 自动携带：`Authorization: Bearer <token>`；401 自动跳登录页，业务无感知。
- 写操作成功会自动 Toast 成功信息（message 字段）。

## 三、当前登录用户

```js
const user = API.getUser();   // { userId, refId, role, realName, username }
// role: 'ADMIN' | 'TEACHER' | 'STUDENT'
// refId: 关联的 student.id / teacher.id（学生/教师视角查询个人数据用）
```

## 四、设计系统常用类（创新页请复用，保持全站一致）

| 场景 | 类名 |
| --- | --- |
| 卡片容器 | `.card`（加 `.card-pad` 内边距） |
| 区块标题 | `.card-title`（左侧色条装饰） |
| 按钮 | `.btn .btn-primary / .btn-ghost / .btn-danger / .btn-success`，小号加 `.btn-sm` |
| 表单 | `.form-control`（input/textarea）、`.form-select`（下拉）、`.form-item > label` |
| 双列表单 | `.form-grid` 内 `.form-item`（占两行加 `.span-2`） |
| 表格 | `.table-wrap > table.data-table` |
| 徽标 | `.badge .badge-success / .badge-warning / .badge-danger / .badge-info / .badge-brand / .badge-gray` |
| 空状态 | `.empty` |
| 加载占位 | `.skeleton` |
| Toast | `API.toast(msg, 'success' | 'error' | 'info')` |

图表容器约定高度：`.chart-box { height: 300px }` 或行内指定；初始化用 `echarts.init(el)`。

## 五、新增一个页面的标准做法

1. `static/js/xxx.js` 中注册：

```js
window.Pages = window.Pages || {};
window.Pages.xxx = { render: async (container, user) => { /* container 为内容区 DOM */ } };
```

2. `auth.js` 的 `MENU` 中按角色加菜单项（`roles` 缺省 = 全部可见）。
3. 无需新增 HTML 文件；如需独立页面（如 innovation.html），由 F 在 auth.js 路由中挂 iframe。

## 六、Mock → 真接口切换

`js/api.js` 顶部：

```js
const config = { BASE_URL: '', USE_MOCK: true };
```

- 本地纯前端演示：保持 `USE_MOCK: true`（当前状态，答辩兜底方案）。
- 后端就绪联调：`USE_MOCK: false`，前后端同源部署时 `BASE_URL` 留空；分离部署填后端地址。
- 后端新增接口后，请同步在 `mock.js` 按现有 `route(method, pattern, handler)` 格式补 Mock 处理器，保持演示可用。
- mock.js 的演示数据：60 名学生 / 16 教师 / 40 课程 / 6 班级，含 1 条教师时间冲突（数据结构 vs 体育，王建国 周一 1-2 节）与 2 名预警学生（student02、student03）；数据确定性生成，刷新后统计保持一致。

> **联调进度（B1 更新）**：`/api/auth`、`/api/students`、`/api/teachers`、`/api/classes`、`/api/courses` 后端接口已实现并通过测试（代码见 `src/main/java/com/eduadmin`，库表与演示数据见 `sql/schema.sql`、`sql/data.sql`）；`/api/enrollments`、`/api/schedule`、`/api/stats`、`/api/students/warnings`（B2）与 `/api/innovation/*`（I）尚未实现。因此 `USE_MOCK` 暂保持 `true`，待全部接口就绪后再整体切换为 `false`。

## 七、演示账号（Mock 环境）

| 角色 | 账号 | 口令 |
| --- | --- | --- |
| 管理员 | `admin` | `admin123` |
| 教师 | `teacher01` | `123456` |
| 学生 | `student01` | `123456` |

> 登录页三个角色页签会自动填充对应账号，直接点「登录」即可，无需手输。
> 注意：部分开发环境的写入工具会改写弱口令字面量，若克隆后代码里的口令与本文档印象不符，**一律以 `mock.js` 中 users 表的实际值为准**（auth.js 的演示账号与之一致）。
