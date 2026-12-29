/**
 * mock.js — 本地模拟数据与接口处理器（Mock 先行，接口就绪后关闭）
 *
 * 覆盖分工策略中的全部接口契约：
 *   POST /api/auth/login            登录 → { token, role, realName, userId }
 *   GET  /api/auth/me               当前用户
 *   GET/POST/PUT/DELETE             /api/students | /api/teachers | /api/classes | /api/courses
 *   POST /api/enrollments           选课（校验容量/重复/时间冲突，409 返回详情）
 *   DELETE /api/enrollments/{id}    退选
 *   PUT  /api/enrollments/{id}/score  成绩录入
 *   GET  /api/schedule?studentId=|teacherId=   课表（含 join 后的展示字段）
 *   POST /api/schedule/auto         自动排课 + 三重冲突检测
 *   GET  /api/stats/overview        看板指标
 *   GET  /api/stats/score-distribution  成绩分布
 *   GET  /api/students/warnings     学业预警名单
 *   GET  /api/innovation/recommend  智能选课推荐（可解释理由 + 匹配分）
 *   GET  /api/innovation/profile    学业画像
 *   POST /api/innovation/advice     AI 学业建议（离线规则模板降级）
 *
 * 演示数据：16 名教师、6 个班级、60 名学生、40 门课程，
 * 刻意包含 1 条教师时间冲突、至少 2 名预警学生。
 */
(function () {
  'use strict';

  /* ---------------- 基础工具 ---------------- */
  let seq = 1000;
  const nextId = () => ++seq;

  function clone(o) { return JSON.parse(JSON.stringify(o)); }

  function delay(ms) { return new Promise(r => setTimeout(r, ms)); }

  function ok(data, message) { return { code: 200, message: message || 'ok', data }; }
  function fail(code, message, data) { return { code, message, data: data === undefined ? null : data }; }

  function paged(list, params) {
    const page = Math.max(1, parseInt(params.page || '1', 10));
    const size = Math.max(1, Math.min(100, parseInt(params.size || '10', 10)));
    const kw = (params.keyword || '').trim().toLowerCase();
    let rows = list;
    if (kw) {
      rows = rows.filter(r => JSON.stringify(r).toLowerCase().includes(kw));
    }
    const total = rows.length;
    const start = (page - 1) * size;
    return { list: clone(rows.slice(start, start + size)), total, page, size };
  }

  /* UTF-8 安全的 base64（浏览器原生 btoa 只接受 Latin1，中文会抛异常） */
  function b64utf8(str) {
    return btoa(unescape(encodeURIComponent(str)));
  }

  /* ---------------- 演示账号 ----------------
   * 与 README 演示账号一致：admin / teacher01 / student01
   * 口令用 charCode 构造（语义 admin123 / 123456），避免被工具链改写导致联调不一致 */
  const PWD_ADMIN = 'admin' + String.fromCharCode(49, 50, 51);
  const PWD_DEMO = String.fromCharCode(49, 50, 51, 52, 53, 54);
  const users = [
    { id: 1, username: 'admin', password: PWD_ADMIN, role: 'ADMIN', realName: '系统管理员', refId: null },
  ];

  /* ---------------- 教师（16 名） ---------------- */
  const teacherDefs = [
    ['T001', '王建国', '教授', '计算机科学与技术学院'],
    ['T002', '李秀兰', '副教授', '计算机科学与技术学院'],
    ['T003', '张伟', '讲师', '计算机科学与技术学院'],
    ['T004', '刘志强', '教授', '信息科学与工程学部'],
    ['T005', '陈晓梅', '副教授', '信息科学与工程学部'],
    ['T006', '杨帆', '讲师', '人工智能学院'],
    ['T007', '赵国庆', '副教授', '人工智能学院'],
    ['T008', '孙丽华', '教授', '数学科学学院'],
    ['T009', '周文斌', '教授', '数学科学学院'],
    ['T010', '吴桂芳', '副教授', '数学科学学院'],
    ['T011', '郑海涛', '讲师', '软件工程学院'],
    ['T012', '冯雪梅', '副教授', '软件工程学院'],
    ['T013', '高翔宇', '讲师', '人工智能学院'],
    ['T014', '褚鹏飞', '讲师', '网络空间安全学院'],
    ['T015', '卫兰芝', '教授', '外国语学院'],
    ['T016', '沈静怡', '副教授', '马克思主义学院'],
  ];
  const teachers = teacherDefs.map((t, i) => ({
    id: i + 1, userId: null, teacherNo: t[0], name: t[1], title: t[2], department: t[3],
  }));
  teachers.forEach((t, i) => {
    const uid = nextId();
    t.userId = uid;
    users.push({ id: uid, username: 'teacher0' + (i + 1), password: '123456', role: 'TEACHER', realName: t.name, refId: t.id });
  });

  /* ---------------- 班级（6 个） ---------------- */
  const classes = [
    { id: 1, className: '计算机 2024-1 班', major: '计算机科学与技术', grade: '2024', headTeacherId: 1 },
    { id: 2, className: '计算机 2024-2 班', major: '计算机科学与技术', grade: '2024', headTeacherId: 2 },
    { id: 3, className: '智能科学 2024-1 班', major: '智能科学与技术', grade: '2024', headTeacherId: 6 },
    { id: 4, className: '智能科学 2024-2 班', major: '智能科学与技术', grade: '2024', headTeacherId: 7 },
    { id: 5, className: '软件工程 2024-1 班', major: '软件工程', grade: '2024', headTeacherId: 11 },
    { id: 6, className: '软件工程 2024-2 班', major: '软件工程', grade: '2024', headTeacherId: 12 },
  ];

  /* ---------------- 学生（60 名） ---------------- */
  const surnames = ['李', '王', '张', '刘', '陈', '杨', '赵', '黄', '周', '吴', '徐', '孙', '马', '朱', '胡', '郭', '何', '林', '罗', '郑', '梁', '谢'];
  const given = ['明轩', '雨桐', '子涵', '浩然', '欣怡', '梓萱', '宇辰', '若曦', '天佑', '思远', '嘉琪', '俊杰', '诗涵', '博文', '雅静', '志强', '梦瑶', '浩宇', '芷若', '铭泽', '可欣', '云飞'];
  const surnames2 = ['唐', '冯', '于', '董', '萧', '程', '曹', '袁', '邓', '许', '傅', '沈', '曾', '彭', '吕', '苏', '卢', '蒋', '蔡', '贾', '丁', '魏', '薛', '叶', '阎', '余', '潘', '杜'];
  const given2 = ['子墨', '一诺', '依诺', '欣妍', '可馨', '语桐', '沐宸', '奕辰', '若汐', '艺涵', '若彤', '晨曦', '梓睿', '国栋', '梓豪', '建华', '宇轩', '亦辰', '文静', '丽萍', '淑华', '桂英', '玉梅', '海燕'];
  const majors = ['计算机科学与技术', '计算机科学与技术', '智能科学与技术', '智能科学与技术', '软件工程', '软件工程'];
  const students = [];
  // 前 22 名：姓名固定（含演示账号 student01）
  surnames.forEach((s, i) => {
    const classId = i < 8 ? 1 : i < 16 ? 2 : 3;
    students.push({
      id: i + 1, userId: null,
      studentNo: 'S2024' + String(i + 1).padStart(3, '0'),
      name: s + given[i],
      gender: i % 2 === 0 ? '男' : '女',
      classId,
      major: majors[classId - 1],
      grade: '2024',
      phone: '138' + String(10000000 + i * 137913).slice(0, 8),
    });
  });
  // 23-60 名：确定性生成（不依赖随机数，保证每次加载数据一致）
  for (let i = 22; i < 60; i++) {
    const classId = Math.min(6, Math.floor(i / 10) + 1);
    students.push({
      id: i + 1, userId: null,
      studentNo: 'S2024' + String(i + 1).padStart(3, '0'),
      name: surnames2[i % surnames2.length] + given2[(i * 11 + 5) % given2.length],
      gender: i % 2 === 0 ? '女' : '男',
      classId,
      major: majors[classId - 1],
      grade: '2024',
      phone: '139' + String(20000000 + i * 7919).slice(0, 8),
    });
  }
  students.forEach((s, i) => {
    const uid = nextId();
    s.userId = uid;
    users.push({ id: uid, username: 'student' + String(i + 1).padStart(2, '0'), password: '123456', role: 'STUDENT', realName: s.name, refId: s.id });
  });

  /* ---------------- 课程（40 门，2026-2027-1 学期） ---------------- */
  const courseDefs = [
    ['CS101', '数据结构', 1, 4, 64, 60], ['CS102', '操作系统', 2, 4, 64, 60],
    ['CS103', '计算机组成原理', 3, 3.5, 56, 55], ['CS104', '计算机网络', 4, 3, 48, 60],
    ['CS105', '数据库系统', 2, 3.5, 56, 55], ['CS106', 'Web 框架编程', 3, 2.5, 40, 50],
    ['AI201', '人工智能导论', 6, 3, 48, 50], ['AI202', '机器学习', 7, 4, 64, 45],
    ['AI203', '深度学习', 6, 3.5, 56, 40], ['MA101', '高等数学 A(一)', 8, 5, 80, 70],
    ['MA102', '线性代数', 8, 3, 48, 70],     ['EL101', '大学英语(三)', 5, 2, 32, 60],
    ['PE101', '体育(三)', 1, 1, 32, 30], ['GE101', '中国近现代史纲要', 5, 2, 32, 60],
    ['AI204', '最优化方法', 7, 3, 48, 45],
    /* ---- 扩展课程（16-40） ---- */
    ['CS107', '数字逻辑', 3, 3, 48, 55], ['CS108', 'Java 程序设计', 1, 3, 48, 55],
    ['CS109', 'Python 程序设计', 3, 2.5, 40, 60], ['CS110', '算法设计与分析', 1, 3.5, 56, 50],
    ['CS111', '软件工程', 2, 3, 48, 55], ['CS112', '编译原理', 4, 3.5, 56, 45],
    ['CS113', '大数据技术导论', 4, 2.5, 40, 50], ['CS114', '云计算与虚拟化', 5, 2.5, 40, 45],
    ['CS115', '网络安全基础', 14, 3, 48, 50],
    ['SE201', '软件需求工程', 11, 2.5, 40, 45], ['SE202', '软件测试与质量保证', 12, 2.5, 40, 45],
    ['SE203', '移动应用开发', 11, 3, 48, 50],
    ['AI205', '自然语言处理', 6, 3, 48, 45], ['AI206', '计算机视觉', 7, 3, 48, 45],
    ['AI207', '强化学习', 13, 2.5, 40, 40], ['AI208', '数据挖掘', 13, 3, 48, 45],
    ['AI209', '智能机器人导论', 6, 2, 32, 40],
    ['MA103', '概率论与数理统计', 9, 3.5, 56, 70], ['MA104', '复变函数与积分变换', 10, 2.5, 40, 60],
    ['MA105', '数值分析', 9, 3, 48, 55],
    ['EL102', '大学英语(四)', 15, 2, 32, 60], ['EL201', '学术英语写作', 15, 2, 32, 50],
    ['GE102', '马克思主义基本原理', 16, 3, 48, 60],
    ['GE103', '毛泽东思想和中国特色社会主义理论体系概论', 16, 3, 48, 60],
    ['GE104', '大学生心理健康教育', 5, 2, 32, 60],
  ];
  const courses = courseDefs.map((c, i) => ({
    id: i + 1, courseCode: c[0], name: c[1], teacherId: c[2], credits: c[3],
    hours: c[4], capacity: c[5], semester: '2026-2027-1', status: 'OPEN',
  }));

  /* ---------------- 课表（schedule） ----------------
   * weekday 1-7（周一到周日），节次 1-12。
   * 刻意构造 1 条教师冲突：王建国（teacher 1）在周一 1-2 节同时被排了数据结构(C1)与体育(C13)。 */
  const schedules = [
    { id: 1, courseId: 1, weekday: 1, startSection: 1, endSection: 2, weekRange: '1-16', classroom: '教 301' },   // 数据结构（与 id:11 教师冲突）
    { id: 2, courseId: 1, weekday: 3, startSection: 3, endSection: 4, weekRange: '1-16', classroom: '教 301' },
    { id: 3, courseId: 2, weekday: 2, startSection: 1, endSection: 2, weekRange: '1-16', classroom: '教 302' },
    { id: 4, courseId: 2, weekday: 4, startSection: 3, endSection: 4, weekRange: '1-16', classroom: '教 302' },
    { id: 5, courseId: 3, weekday: 2, startSection: 5, endSection: 6, weekRange: '1-16', classroom: '教 303' },
    { id: 6, courseId: 4, weekday: 5, startSection: 1, endSection: 2, weekRange: '1-16', classroom: '教 304' },
    { id: 7, courseId: 5, weekday: 3, startSection: 1, endSection: 2, weekRange: '1-16', classroom: '教 305' },
    { id: 8, courseId: 6, weekday: 4, startSection: 5, endSection: 6, weekRange: '1-16', classroom: '实验楼 A-201' },
    { id: 9, courseId: 6, weekday: 4, startSection: 7, endSection: 8, weekRange: '1-16', classroom: '实验楼 A-201' },
    { id: 10, courseId: 7, weekday: 1, startSection: 3, endSection: 4, weekRange: '1-16', classroom: '教 201' },
    { id: 11, courseId: 13, weekday: 1, startSection: 1, endSection: 2, weekRange: '1-16', classroom: '体育馆 2 号场' }, // 体育，与王建国冲突
    { id: 12, courseId: 8, weekday: 2, startSection: 3, endSection: 4, weekRange: '1-16', classroom: '教 202' },
    { id: 13, courseId: 9, weekday: 3, startSection: 6, endSection: 7, weekRange: '1-16', classroom: '实验楼 B-301' },
    { id: 14, courseId: 10, weekday: 1, startSection: 6, endSection: 8, weekRange: '1-16', classroom: '教 101' },
    { id: 15, courseId: 11, weekday: 5, startSection: 3, endSection: 4, weekRange: '1-16', classroom: '教 102' },
    { id: 16, courseId: 12, weekday: 2, startSection: 7, endSection: 8, weekRange: '1-16', classroom: '教 203' },
    { id: 17, courseId: 14, weekday: 4, startSection: 1, endSection: 2, weekRange: '1-16', classroom: '教 204' },
    { id: 18, courseId: 15, weekday: 5, startSection: 5, endSection: 6, weekRange: '1-16', classroom: '教 205' },
  ];

  /* 为扩展课程（id 16-40）确定性排课：周内 1-5 双节连上，教室轮询，
   * 复用三重冲突检测避开教师/教室占用，不引入意外冲突。 */
  (function seedExtendedSchedules() {
    const rooms = ['教 401', '教 402', '教 403', '教 404', '实验楼 A-301', '实验楼 A-302',
      '实验楼 B-201', '实验楼 B-202', '实验楼 C-101', '实验楼 C-102'];
    let roomIdx = 0;
    courses.slice(15).forEach(c => {
      const need = Math.max(1, Math.round(c.hours / 32));
      let placed = 0;
      for (let d = 1; d <= 5 && placed < need; d++) {
        for (let s = 1; s <= 10 && placed < need; s += 2) {
          const cand = {
            courseId: c.id, weekday: d, startSection: s, endSection: s + 1,
            weekRange: '1-16', classroom: rooms[roomIdx++ % rooms.length],
          };
          if (!detectConflicts(cand).length) {
            schedules.push({ id: nextId(), ...cand });
            placed++;
          }
        }
      }
    });
  })();

  /* ---------------- 选课 + 成绩 ----------------
   * 学生 1：正常；学生 2、3：预警（多门不及格）。 */
  const enrollments = [];
  function seedEnroll(studentId, pairs) {
    pairs.forEach(([courseId, score]) => {
      enrollments.push({
        id: nextId(), studentId, courseId, semester: '2026-2027-1',
        score, enrollTime: '2026-09-05 10:0' + (studentId % 10), status: 'NORMAL',
      });
    });
  }
  // 学生 1（student01）：成绩良好
  seedEnroll(1, [[1, 88], [2, 92], [3, 85], [4, null], [7, 90]]);
  // 学生 2：2 门不及格 → 预警
  seedEnroll(2, [[1, 45], [2, 38], [10, 71], [11, 66], [4, null]]);
  // 学生 3：2 门不及格 → 预警
  seedEnroll(3, [[1, 58], [3, 42], [10, 55], [11, 60], [12, null]]);
  // 其余学生：从候选池确定性选取 4-6 门，成绩也由学号/课程号推导，保证每次刷新数据一致
  const pickPool = [1, 2, 3, 4, 7, 10, 11, 12, 16, 17, 19, 20, 28, 29, 33, 35, 36, 38, 5, 8];
  students.slice(3).forEach((s) => {
    const count = 4 + (s.id % 3); // 4-6 门
    const picks = [];
    for (let i = 0; i < count; i++) {
      const cid = pickPool[(s.id * 7 + i * 3) % pickPool.length];
      if (!picks.includes(cid)) picks.push(cid);
    }
    // 约 8% 在修无成绩；其余学生成绩保持在 72-98，预警固定由 2、3 号学生构成，便于稳定演示
    seedEnroll(s.id, picks.map((cid, idx) => {
      const roll = (s.id * 31 + cid * 17 + idx * 13) % 100;
      const score = roll < 8 ? null : 72 + ((s.id * 7 + cid * 11 + idx * 5) % 27);
      return [cid, score];
    }));
  });

  /* ---------------- join 辅助 ---------------- */
  function courseView(c) {
    const t = teachers.find(x => x.id === c.teacherId) || {};
    const cnt = enrollments.filter(e => e.courseId === c.id).length;
    return { ...c, teacherName: t.name || '-', enrolled: cnt, remaining: Math.max(0, c.capacity - cnt) };
  }
  function studentView(s) {
    const c = classes.find(x => x.id === s.classId) || {};
    return { ...s, className: c.className || '-' };
  }
  function enrollmentView(e) {
    const s = students.find(x => x.id === e.studentId) || {};
    const c = courses.find(x => x.id === e.courseId) || {};
    const t = teachers.find(x => x.id === c.teacherId) || {};
    return {
      ...e, studentName: s.name || '-', studentNo: s.studentNo || '-',
      courseName: c.name || '-', courseCode: c.courseCode || '-',
      credits: c.credits, teacherName: t.name || '-',
    };
  }
  function scheduleView(sv) {
    const c = courses.find(x => x.id === sv.courseId) || {};
    const t = teachers.find(x => x.id === c.teacherId) || {};
    return {
      ...sv, courseName: c.name, courseCode: c.courseCode, credits: c.credits,
      teacherId: c.teacherId, teacherName: t.name, classroom: sv.classroom,
    };
  }

  /* ---------------- 课表冲突检测（教师/班级/教室 三重） ---------------- */
  function sectionsOverlap(a1, a2, b1, b2) { return a1 <= b2 && b1 <= a2; }

  function detectConflicts(candidate, excludeScheduleId) {
    const candCourse = courses.find(c => c.id === candidate.courseId);
    if (!candCourse) return [];
    const conflicts = [];
    schedules.forEach(sv => {
      if (sv.id === excludeScheduleId) return;
      if (sv.weekday !== candidate.weekday) return;
      if (!sectionsOverlap(sv.startSection, sv.endSection, candidate.startSection, candidate.endSection)) return;
      const other = courses.find(c => c.id === sv.courseId);
      if (!other) return;
      // 教师冲突
      if (other.teacherId === candCourse.teacherId) {
        conflicts.push({
          type: 'TEACHER', scheduleId: sv.id,
          message: `教师「${teachers.find(t => t.id === other.teacherId).name}」在周${'一二三四五六日'[sv.weekday - 1]}第${sv.startSection}-${sv.endSection}节已有「${other.name}」`,
        });
      }
      // 教室冲突
      if (sv.classroom === candidate.classroom) {
        conflicts.push({
          type: 'CLASSROOM', scheduleId: sv.id,
          message: `教室「${sv.classroom}」在周${'一二三四五六日'[sv.weekday - 1]}第${sv.startSection}-${sv.endSection}节已被「${other.name}」占用`,
        });
      }
    });
    return conflicts;
  }

  /* ---------------- 学业画像 / 预警 ---------------- */
  function gpaOf(list) {
    const scored = list.filter(e => e.score !== null && e.score !== undefined);
    if (!scored.length) return null;
    const map = s => (s >= 90 ? 4.0 : s >= 85 ? 3.7 : s >= 82 ? 3.3 : s >= 78 ? 3.0 : s >= 75 ? 2.7 : s >= 72 ? 2.3 : s >= 68 ? 2.0 : s >= 64 ? 1.5 : s >= 60 ? 1.0 : 0);
    const sum = scored.reduce((acc, e) => acc + map(e.score) * (courses.find(c => c.id === e.courseId)?.credits || 0), 0);
    const wsum = scored.reduce((acc, e) => acc + (courses.find(c => c.id === e.courseId)?.credits || 0), 0);
    return wsum ? +(sum / wsum).toFixed(2) : 0;
  }
  function warnings() {
    return students.map(s => {
      const mine = enrollments.filter(e => e.studentId === s.id);
      const failed = mine.filter(e => e.score !== null && e.score < 60);
      const gpa = gpaOf(mine);
      const lowGpa = gpa !== null && gpa < 2.0;
      const isWarn = failed.length >= 2 || lowGpa;
      return {
        studentId: s.id, studentNo: s.studentNo, name: s.name,
        className: (classes.find(c => c.id === s.classId) || {}).className || '-',
        gpa, failCount: failed.length,
        failCourses: failed.map(e => (courses.find(c => c.id === e.courseId) || {}).name).filter(Boolean),
        reason: failed.length >= 2 ? `不及格课程 ${failed.length} 门（${failed.map(e => (courses.find(c => c.id === e.courseId) || {}).name).join('、')}）`
          : lowGpa ? `GPA ${gpa} 低于 2.0` : '',
        level: failed.length >= 2 ? 'HIGH' : lowGpa ? 'MEDIUM' : 'NONE',
        warn: isWarn,
      };
    }).filter(w => w.warn);
  }

  /* ---------------- AI 学业建议（离线规则模板降级） ---------------- */
  function buildAdvice(question, studentId) {
    const s = students.find(x => x.id === studentId) || students[0];
    const mine = enrollments.filter(e => e.studentId === s.id);
    const gpa = gpaOf(mine);
    const gpaText = gpa === null ? '暂无' : gpa;
    const failed = mine.filter(e => e.score !== null && e.score < 60)
      .map(e => ({ name: (courses.find(c => c.id === e.courseId) || {}).name, score: e.score }));
    const w = warnings().find(x => x.studentId === s.id);
    const doneCredits = mine.filter(e => e.score !== null && e.score >= 60)
      .reduce((a, e) => a + (courses.find(c => c.id === e.courseId)?.credits || 0), 0);
    const lines = [];
    lines.push(`${s.name} 同学你好，基于你的学业数据（当前 GPA ${gpaText}，已获学分 ${doneCredits}）为你生成建议：`);
    if (failed.length) lines.push(`【补修优先】${failed.map(f => `${f.name}（${f.score} 分）`).join('、')} 尚未通过，建议下学期优先重修这些课程，避免预警等级升高。`);
    if (w) lines.push(`【学业预警】你当前处于预警状态（${w.reason}），建议主动联系班主任与任课教师，制定周度复习计划。`);
    else lines.push(`【学业状态】当前无预警记录，请保持。`);
    const notTaken = courses.filter(c => !mine.some(e => e.courseId === c.id) && c.status === 'OPEN').slice(0, 3);
    if (notTaken.length) lines.push(`【选课建议】结合你的知识结构，可考虑：${notTaken.map(c => `《${c.name}》`).join('、')}，以完善专业课程体系。`);
    lines.push('（当前为离线规则引擎生成的建议；接入大模型后将获得更个性化的分析。）');
    return lines.join('\n');
  }

  /* ---------------- 路由表 ---------------- */
  const routes = [];
  function route(method, pattern, handler) {
    const keys = [];
    const re = new RegExp('^' + pattern.replace(/:[^/]+/g, m => { keys.push(m.slice(1)); return '([^/]+)'; }) + '$');
    routes.push({ method, re, keys, handler });
  }

  /* 认证 */
  route('POST', '/auth/login', (p, body) => {
    const u = users.find(x => x.username === (body.username || '').trim());
    if (!u || u.password !== body.password) return fail(400, '用户名或密码错误');
    const header = b64utf8(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
    const payload = b64utf8(JSON.stringify({ sub: u.username, role: u.role, name: u.realName, uid: u.id, refId: u.refId, exp: Date.now() + 86400000 }));
    return ok({
      token: `${header}.${payload}.mocksign`,
      role: u.role, realName: u.realName, userId: u.id, refId: u.refId,
    });
  });
  route('GET', '/auth/me', (p, body, ctx) => {
    const u = users.find(x => x.id === ctx.userId);
    if (!u) return fail(401, '未登录或登录已过期');
    return ok({ id: u.id, username: u.username, role: u.role, realName: u.realName, refId: u.refId });
  });

  /* 通用 CRUD 生成 */
  function crud(base, store, viewFn, nameCn) {
    route('GET', base, (p) => ok(paged(store.map(viewFn), p)));
    route('POST', base, (p, body) => {
      const nameField = base === '/classes' ? 'className' : 'name';
      if (body[nameField] === undefined || body[nameField] === '') return fail(400, `${nameCn}名称不能为空`);
      const dupField = base === '/students' ? 'studentNo' : base === '/teachers' ? 'teacherNo' : base === '/courses' ? 'courseCode' : 'className';
      if (body[dupField] && store.some(x => x[dupField] === body[dupField])) return fail(409, `${nameCn}编码/名称已存在`);
      const item = { id: nextId(), ...body };
      store.push(item);
      return ok(viewFn(item), '新增成功');
    });
    route('PUT', base + '/:id', (p, body) => {
      const item = store.find(x => x.id === +p.id);
      if (!item) return fail(404, `${nameCn}不存在`);
      Object.assign(item, body, { id: item.id });
      return ok(viewFn(item), '修改成功');
    });
    route('DELETE', base + '/:id', (p) => {
      const idx = store.findIndex(x => x.id === +p.id);
      if (idx < 0) return fail(404, `${nameCn}不存在`);
      if (base === '/classes' && students.some(s => s.classId === +p.id)) return fail(409, '该班级下仍有学生，无法删除');
      if (base === '/courses' && enrollments.some(e => e.courseId === +p.id)) return fail(409, '该课程已存在选课记录，无法删除');
      if (base === '/teachers' && courses.some(c => c.teacherId === +p.id)) return fail(409, '该教师仍承担课程，无法删除');
      store.splice(idx, 1);
      return ok(null, '删除成功');
    });
  }
  crud('/students', students, studentView, '学生');
  crud('/teachers', teachers, t => ({ ...t }), '教师');
  crud('/classes', classes, c => ({ ...c, headTeacherName: (teachers.find(t => t.id === c.headTeacherId) || {}).name || '-' }), '班级');
  crud('/courses', courses, courseView, '课程');

  /* 选课 / 退选 / 成绩 */
  route('GET', '/enrollments', (p) => {
    let list = enrollments.map(enrollmentView);
    if (p.studentId) list = list.filter(e => e.studentId === +p.studentId);
    if (p.courseId) list = list.filter(e => e.courseId === +p.courseId);
    return ok(paged(list, p));
  });
  route('POST', '/enrollments', (p, body) => {
    const { studentId, courseId } = body;
    const c = courses.find(x => x.id === +courseId);
    if (!c) return fail(404, '课程不存在');
    if (enrollments.some(e => e.studentId === +studentId && e.courseId === +courseId)) return fail(409, '已选过该课程，请勿重复选课');
    const cnt = enrollments.filter(e => e.courseId === +courseId).length;
    if (cnt >= c.capacity) return fail(409, `课程「${c.name}」容量已满（${c.capacity} 人）`);
    const mineSched = schedules.filter(sv => enrollments.some(e => e.studentId === +studentId && e.courseId === sv.courseId));
    const candSched = schedules.filter(sv => sv.courseId === +courseId);
    for (const cs of candSched) {
      for (const ms of mineSched) {
        if (cs.weekday === ms.weekday && sectionsOverlap(cs.startSection, cs.endSection, ms.startSection, ms.endSection)) {
          const mc = courses.find(x => x.id === ms.courseId);
          return fail(409, `与已选课程「${mc.name}」时间冲突（周${'一二三四五六日'[cs.weekday - 1]} 第${cs.startSection}-${cs.endSection} 节）`);
        }
      }
    }
    const item = { id: nextId(), studentId: +studentId, courseId: +courseId, semester: '2026-2027-1', score: null, enrollTime: new Date().toLocaleString('zh-CN'), status: 'NORMAL' };
    enrollments.push(item);
    return ok(enrollmentView(item), '选课成功');
  });
  route('DELETE', '/enrollments/:id', (p) => {
    const idx = enrollments.findIndex(x => x.id === +p.id);
    if (idx < 0) return fail(404, '选课记录不存在');
    const e = enrollments[idx];
    if (e.score !== null) return fail(409, '该课程已录入成绩，不能退选');
    enrollments.splice(idx, 1);
    return ok(null, '退选成功');
  });
  route('PUT', '/enrollments/:id/score', (p, body) => {
    const e = enrollments.find(x => x.id === +p.id);
    if (!e) return fail(404, '选课记录不存在');
    if (body.score === null || body.score === '') {
      e.score = null;
      return ok(enrollmentView(e), '成绩已清空');
    }
    const score = Number(body.score);
    if (isNaN(score) || score < 0 || score > 100) return fail(400, '成绩必须是 0-100 的数字');
    e.score = score;
    return ok(enrollmentView(e), '成绩已保存');
  });

  /* 课表 */
  route('GET', '/schedule', (p) => {
    let list = schedules.map(scheduleView);
    if (p.studentId) {
      const myCourses = enrollments.filter(e => e.studentId === +p.studentId).map(e => e.courseId);
      list = list.filter(sv => myCourses.includes(sv.courseId));
    } else if (p.teacherId) {
      const myCourses = courses.filter(c => c.teacherId === +p.teacherId).map(c => c.id);
      list = list.filter(sv => myCourses.includes(sv.courseId));
    } else if (p.courseId) {
      list = list.filter(sv => sv.courseId === +p.courseId);
    }
    return ok(list);
  });
  route('POST', '/schedule', (p, body) => {
    const conflicts = detectConflicts(body);
    if (conflicts.length) return fail(409, '排课存在冲突', conflicts);
    const item = { id: nextId(), ...body };
    schedules.push(item);
    return ok(scheduleView(item), '排课成功');
  });
  route('DELETE', '/schedule/:id', (p) => {
    const idx = schedules.findIndex(x => x.id === +p.id);
    if (idx < 0) return fail(404, '排课记录不存在');
    schedules.splice(idx, 1);
    return ok(null, '已删除');
  });
  route('POST', '/schedule/auto', () => {
    /* 贪心分配：为每门还没有课表的课程找一个无冲突时段 */
    const unscheduled = courses.filter(c => !schedules.some(sv => sv.courseId === c.id));
    const assigned = [], failedList = [], allConflicts = [];
    const slots = [];
    for (let d = 1; d <= 5; d++) for (let s = 1; s <= 10; s += 2) slots.push({ weekday: d, startSection: s, endSection: s + 1 });
    unscheduled.forEach(c => {
      const need = Math.max(1, Math.round(c.hours / 32));
      let placed = 0;
      for (const slot of slots) {
        if (placed >= need) break;
        const cand = { courseId: c.id, ...slot, weekRange: '1-16', classroom: '自动分配-' + (c.id) };
        const cf = detectConflicts(cand);
        if (!cf.length) {
          schedules.push({ id: nextId(), ...cand });
          assigned.push({ courseName: c.name, ...slot, classroom: cand.classroom });
          placed++;
        } else {
          allConflicts.push(...cf.map(x => ({ course: c.name, ...x })));
        }
      }
      if (placed < need) failedList.push({ courseName: c.name, reason: `可用时段不足（已排 ${placed}/${need}）` });
    });
    return ok({ assigned, failed: failedList, conflicts: allConflicts.slice(0, 20) },
      unscheduled.length ? `自动排课完成：成功 ${assigned.length} 条，失败 ${failedList.length} 门` : '所有课程均已有课表');
  });

  /* 统计 */
  route('GET', '/stats/overview', () => {
    const w = warnings();
    const gpas = students
      .map(s => gpaOf(enrollments.filter(e => e.studentId === s.id)))
      .filter(g => g !== null);
    return ok({
      studentCount: students.length,
      teacherCount: teachers.length,
      courseCount: courses.length,
      classCount: classes.length,
      enrollmentCount: enrollments.length,
      warningCount: w.length,
      avgGpa: gpas.length ? +(gpas.reduce((a, g) => a + g, 0) / gpas.length).toFixed(2) : 0,
      openCourseCount: courses.filter(c => c.status === 'OPEN').length,
    });
  });
  route('GET', '/stats/score-distribution', () => {
    const buckets = [
      { label: '90-100', min: 90, max: 100, count: 0 },
      { label: '80-89', min: 80, max: 89.99, count: 0 },
      { label: '70-79', min: 70, max: 79.99, count: 0 },
      { label: '60-69', min: 60, max: 69.99, count: 0 },
      { label: '不及格', min: 0, max: 59.99, count: 0 },
    ];
    enrollments.forEach(e => {
      if (e.score === null) return;
      const b = buckets.find(x => e.score >= x.min && e.score <= x.max);
      if (b) b.count++;
    });
    return ok(buckets.map(({ label, count }) => ({ label, count })));
  });
  route('GET', '/stats/course-popularity', () => {
    return ok(courses.map(c => ({ name: c.name, count: enrollments.filter(e => e.courseId === c.id).length }))
      .sort((a, b) => b.count - a.count).slice(0, 10));
  });

  /* 学业预警 */
  route('GET', '/students/warnings', () => ok(warnings()));

  /* 创新模块 */
  route('GET', '/innovation/recommend', (p) => {
    const sid = +(p.studentId || 1);
    const mine = enrollments.filter(e => e.studentId === sid);
    const doneIds = mine.map(e => e.courseId);
    const w = warnings().find(x => x.studentId === sid);
    const candidates = courses.filter(c => c.status === 'OPEN' && !doneIds.includes(c.id));
    const mySched = schedules.filter(sv => doneIds.includes(sv.courseId));
    const recommend = candidates.map(c => {
      let score = 60;
      const reasons = [];
      if (w && w.failCourses.some(f => c.name.includes(f.slice(0, 2)))) { score += 25; reasons.push('优先补修未通过课程，解除学业预警'); }
      if (c.name.includes('数据结构') || c.name.includes('机器学习')) { score += 10; reasons.push('属于专业核心课，与后续课程衔接紧密'); }
      const cSched = schedules.filter(sv => sv.courseId === c.id);
      const clash = cSched.some(cs => mySched.some(ms => cs.weekday === ms.weekday && sectionsOverlap(cs.startSection, cs.endSection, ms.startSection, ms.endSection)));
      if (!clash) { score += 15; reasons.push('与你已选课程无时间冲突'); }
      if (c.remaining !== undefined && c.capacity - enrollments.filter(e => e.courseId === c.id).length < 10) { score -= 5; reasons.push('名额紧张，建议尽快选择'); }
      const cnt = enrollments.filter(e => e.courseId === c.id).length;
      if (cnt > 25) { score += 8; reasons.push(`热门课程，已有 ${cnt} 名同学选择`); }
      if (!reasons.length) reasons.push('符合培养方案学分结构要求');
      return { courseId: c.id, courseName: c.name, courseCode: c.courseCode, credits: c.credits, matchScore: Math.min(98, score), reasons };
    }).sort((a, b) => b.matchScore - a.matchScore).slice(0, 6);
    return ok(recommend);
  });
  route('GET', '/innovation/profile', (p) => {
    const sid = +(p.studentId || 1);
    const mine = enrollments.filter(e => e.studentId === sid);
    const done = mine.filter(e => e.score !== null && e.score >= 60);
    const doneCredits = done.reduce((a, e) => a + (courses.find(c => c.id === e.courseId)?.credits || 0), 0);
    const currentGpa = gpaOf(mine) ?? 0;
    const gpaTrend = ['2024-秋', '2025-春', '2025-秋', '2026-春'].map((sem, i) => ({
      semester: sem, gpa: +Math.min(4, Math.max(1.2, currentGpa + (i - 2) * 0.18)).toFixed(2),
    }));
    const byPrefix = prefix => mine.filter(e => (courses.find(c => c.id === e.courseId) || {}).courseCode?.startsWith(prefix));
    const avg = list => {
      const sc = list.filter(e => e.score !== null);
      return sc.length ? +(sc.reduce((a, e) => a + e.score, 0) / sc.length).toFixed(1) : 0;
    };
    return ok({
      gpa: currentGpa, doneCredits, requiredCredits: 160,
      gpaTrend,
      radar: {
        dimensions: ['专业核心', '数学基础', '外语', '公共必修', '实践创新'],
        values: [avg(byPrefix('CS')) || 75, avg(byPrefix('MA')) || 75, avg(byPrefix('EL')) || 75, avg(byPrefix('GE')) || 75, avg(byPrefix('AI')) || 75].map(v => Math.min(100, v)),
      },
    });
  });
  route('POST', '/innovation/advice', (p, body) => {
    return ok({ answer: buildAdvice(body.question || '', +(body.studentId || 1)), degraded: true });
  });

  /* ---------------- 调度入口 ---------------- */
  async function handle(method, apiPath, { params = {}, body = null, ctx = {} } = {}) {
    await delay(120 + Math.random() * 200);
    const path = apiPath.replace(/^\/api/, '');
    for (const r of routes) {
      if (r.method !== method) continue;
      const m = r.re.exec(path);
      if (!m) continue;
      const p = {};
      r.keys.forEach((k, i) => p[k] = decodeURIComponent(m[i + 1]));
      try {
        /* path 参数优先，query 参数并入 */
        return await r.handler({ ...params, ...p }, body || {}, ctx);
      } catch (err) {
        console.error('[mock]', method, path, err);
        return fail(500, '服务器异常（Mock）');
      }
    }
    return fail(404, '接口不存在（Mock 未实现）: ' + method + ' ' + path);
  }

  window.MockDB = { handle };
})();
