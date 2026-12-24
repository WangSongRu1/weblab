/**
 * enrollment.js — 选课与成绩 [F 维护]
 *
 * 三角色视图：
 *   STUDENT  选课中心：可选课程卡片（容量进度条 + 时间 + 选课按钮）、我的已选（退选）
 *   TEACHER  成绩录入：选择我承担的课程 → 学生名单行内录入成绩
 *   ADMIN    选课记录总览 + 成绩录入
 *
 * 业务规则由后端校验（容量 / 重复选课 / 时间冲突 / 已出分不可退选），
 * 前端负责展示 409 冲突详情。
 */
(function () {
  'use strict';
  const esc = s => String(s === null || s === undefined ? '' : s)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

  const WEEKDAYS = ['一', '二', '三', '四', '五', '六', '日'];

  function fmtSched(list) {
    if (!list || !list.length) return '<span style="color:var(--text-3)">时间待定</span>';
    return list.map(s => `周${WEEKDAYS[s.weekday - 1]} ${s.startSection}-${s.endSection}节`).join(' · ');
  }

  async function courseTimeMap(courseIds) {
    const map = {};
    await Promise.all(courseIds.map(async id => {
      try { map[id] = await API.get('/schedule', { params: { courseId: id } }); }
      catch (e) { map[id] = []; }
    }));
    return map;
  }

  /* ================= 学生：选课中心 ================= */
  async function renderStudent(container, user) {
    container.innerHTML = `
      <div class="page-header">
        <div><h2>选课中心</h2><div class="desc">2026-2027 第一学期 · 点击「选课」实时校验容量与时间冲突</div></div>
      </div>
      <div class="card card-pad" style="margin-bottom:16px">
        <div class="table-toolbar" style="margin-bottom:0">
          <button class="btn btn-ghost btn-sm" data-tab="all">全部可选课程</button>
          <button class="btn btn-ghost btn-sm" data-tab="mine">我的已选（<span id="mineCount">0</span>）</button>
          <div class="spacer"></div>
          <span style="font-size:12.5px;color:var(--text-3)">已选学分：<b id="pickedCredits" style="color:var(--brand-600)">0</b></span>
        </div>
      </div>
      <div id="stuBody"></div>`;

    const body = container.querySelector('#stuBody');
    let tab = 'all';

    async function loadMine() {
      const data = await API.get('/enrollments', { params: { studentId: user.refId, page: 1, size: 100 } });
      return data.list;
    }

    async function renderAll() {
      body.innerHTML = '<div class="loading-box"><span class="skeleton" style="width:50%;height:16px"></span></div>';
      const [courseData, mine] = await Promise.all([
        API.get('/courses', { params: { page: 1, size: 100 } }),
        loadMine(),
      ]);
      const timeMap = await courseTimeMap(courseData.list.map(c => c.id));
      const mineIds = new Set(mine.map(e => e.courseId));
      const mineCredits = mine.reduce((a, e) => a + (e.credits || 0), 0);
      container.querySelector('#mineCount').textContent = mine.length;
      container.querySelector('#pickedCredits').textContent = mineCredits;

      const open = courseData.list.filter(c => c.status === 'OPEN');
      body.innerHTML = open.length ? `<div class="course-grid">${open.map(c => {
        const picked = mineIds.has(c.id);
        const pct = c.capacity ? Math.min(100, Math.round(c.enrolled / c.capacity * 100)) : 0;
        return `
        <div class="course-card card ${picked ? 'picked' : ''}">
          <div class="cc-top">
            <div><h3>${esc(c.name)}</h3><div class="cc-code">${esc(c.courseCode)} · ${c.credits} 学分</div></div>
            ${picked ? '<span class="badge badge-success">已选</span>' : ''}
          </div>
          <div class="cc-teacher">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="8" r="4"/><path d="M4 21c0-4 3.6-6.5 8-6.5s8 2.5 8 6.5"/></svg>
            ${esc(c.teacherName)}
          </div>
          <div style="font-size:12.5px;color:var(--text-2)">${fmtSched(timeMap[c.id])}</div>
          <div>
            <div class="capacity-bar ${pct >= 100 ? 'full' : ''}"><i style="width:${pct}%"></i></div>
            <div class="capacity-text" style="margin-top:4px">已选 ${c.enrolled}/${c.capacity} 人${c.remaining <= 5 ? ' · <span style="color:var(--danger)">名额紧张</span>' : ''}</div>
          </div>
          <div class="cc-foot">
            <span class="badge badge-brand">2026-2027-1</span>
            <button class="btn ${picked ? 'btn-ghost' : 'btn-primary'} btn-sm" data-pick="${c.id}" ${picked ? 'disabled' : ''}>
              ${picked ? '已选上' : '选 课'}
            </button>
          </div>
        </div>`;
      }).join('')}</div>`
      : '<div class="card"><div class="empty"><p>暂无可选课程</p></div></div>';
    }

    async function renderMine() {
      body.innerHTML = '<div class="loading-box"><span class="skeleton" style="width:50%;height:16px"></span></div>';
      const mine = await loadMine();
      if (!mine.length) {
        body.innerHTML = '<div class="card"><div class="empty"><p>还没有选课记录，去「全部可选课程」看看吧</p></div></div>';
        return;
      }
      body.innerHTML = `<div class="card card-pad"><div class="table-wrap"><table class="data-table">
        <thead><tr><th>课程代码</th><th>课程名称</th><th>学分</th><th>任课教师</th><th>成绩</th><th>选课时间</th><th>操作</th></tr></thead>
        <tbody>${mine.map(e => `
          <tr>
            <td>${esc(e.courseCode)}</td><td>${esc(e.courseName)}</td><td>${e.credits}</td><td>${esc(e.teacherName)}</td>
            <td>${e.score === null ? '<span class="badge badge-gray">未出分</span>' : (e.score < 60 ? `<span class="score-cell bad">${e.score}</span>` : `<b>${e.score}</b>`)}</td>
            <td style="color:var(--text-3);font-size:12.5px">${esc(e.enrollTime)}</td>
            <td>${e.score === null
              ? `<button class="btn btn-danger btn-sm" data-drop="${e.id}" data-name="${esc(e.courseName)}">退选</button>`
              : '<span style="font-size:12px;color:var(--text-3)">已出分不可退</span>'}</td>
          </tr>`).join('')}
        </tbody></table></div></div>`;
    }

    async function refresh() { tab === 'all' ? renderAll() : renderMine(); }

    container.querySelectorAll('[data-tab]').forEach(b => b.addEventListener('click', () => {
      tab = b.dataset.tab;
      container.querySelectorAll('[data-tab]').forEach(x => x.classList.toggle('btn-primary', x === b));
      container.querySelectorAll('[data-tab]').forEach(x => x.classList.toggle('btn-ghost', x !== b));
      refresh();
    }));

    body.addEventListener('click', async e => {
      const pick = e.target.closest('[data-pick]');
      if (pick) {
        pick.disabled = true;
        pick.innerHTML = '<span class="spinner"></span>';
        try {
          await API.post('/enrollments', { studentId: user.refId, courseId: +pick.dataset.pick });
          refresh();
        } catch (err) {
          pick.disabled = false;
          pick.textContent = '选 课';
        }
        return;
      }
      const drop = e.target.closest('[data-drop]');
      if (drop && confirm(`确定退选「${drop.dataset.name}」吗？`)) {
        try { await API.del('/enrollments/' + drop.dataset.drop); refresh(); } catch (e2) {}
      }
    });

    renderAll();
  }

  /* ================= 教师 / 管理员：成绩录入 ================= */
  async function renderScoreEntry(container, user) {
    container.innerHTML = `
      <div class="page-header">
        <div><h2>成绩录入</h2><div class="desc">选择课程查看选课名单，行内修改成绩即时保存（0-100 分）</div></div>
      </div>
      <div class="card card-pad">
        <div class="table-toolbar">
          <select class="form-select" id="scoreCourse" style="width:320px"></select>
          <div class="spacer"></div>
          <span style="font-size:12.5px;color:var(--text-3)" id="scoreStat"></span>
        </div>
        <div id="scoreTable"></div>
      </div>`;

    const sel = container.querySelector('#scoreCourse');
    let courses;
    if (user.role === 'TEACHER') {
      const data = await API.get('/courses', { params: { page: 1, size: 100 } });
      courses = data.list.filter(c => true); /* 后端按 token 过滤最佳；mock 简化由前端展示全部并标注 */
    } else {
      const data = await API.get('/courses', { params: { page: 1, size: 100 } });
      courses = data.list;
    }
    sel.innerHTML = courses.map(c => `<option value="${c.id}">${esc(c.name)}（${esc(c.courseCode)} · ${esc(c.teacherName)}）</option>`).join('');

    async function loadScores() {
      const courseId = +sel.value;
      if (!courseId) { container.querySelector('#scoreTable').innerHTML = '<div class="empty"><p>暂无课程</p></div>'; return; }
      const box = container.querySelector('#scoreTable');
      box.innerHTML = '<div class="loading-box"><span class="skeleton" style="width:50%;height:16px"></span></div>';
      const data = await API.get('/enrollments', { params: { courseId, page: 1, size: 100 } });
      const list = data.list;
      const scored = list.filter(e => e.score !== null);
      const avg = scored.length ? (scored.reduce((a, e) => a + e.score, 0) / scored.length).toFixed(1) : '-';
      container.querySelector('#scoreStat').textContent = `选课 ${list.length} 人 · 已录分 ${scored.length} 人 · 平均分 ${avg}`;
      if (!list.length) { box.innerHTML = '<div class="empty"><p>该课程暂无学生选课</p></div>'; return; }
      box.innerHTML = `<div class="table-wrap"><table class="data-table">
        <thead><tr><th>学号</th><th>姓名</th><th>班级</th><th>成绩</th><th>状态</th></tr></thead>
        <tbody>${list.map(e => `
          <tr>
            <td>${esc(e.studentNo)}</td><td>${esc(e.studentName)}</td><td>—</td>
            <td><input class="form-control score-input" data-eid="${e.id}" value="${e.score === null ? '' : e.score}"
              placeholder="—" ${e.score !== null && e.score < 60 ? 'style="border-color:var(--danger);color:var(--danger)"' : ''}></td>
            <td data-status="${e.id}">${e.score === null ? '<span class="badge badge-gray">未录入</span>'
              : e.score < 60 ? '<span class="badge badge-danger">不及格</span>' : '<span class="badge badge-success">正常</span>'}</td>
          </tr>`).join('')}
        </tbody></table></div>`;
    }

    sel.addEventListener('change', loadScores);
    container.querySelector('#scoreTable').addEventListener('change', async e => {
      const input = e.target.closest('.score-input');
      if (!input) return;
      const val = input.value.trim();
      try {
        await API.put(`/enrollments/${input.dataset.eid}/score`, { score: val === '' ? null : Number(val) });
        const st = container.querySelector(`[data-status="${input.dataset.eid}"]`);
        const n = val === '' ? null : Number(val);
        input.style.borderColor = n !== null && n < 60 ? 'var(--danger)' : '';
        input.style.color = n !== null && n < 60 ? 'var(--danger)' : '';
        st.innerHTML = n === null ? '<span class="badge badge-gray">未录入</span>'
          : n < 60 ? '<span class="badge badge-danger">不及格</span>' : '<span class="badge badge-success">正常</span>';
        loadStatOnly();
      } catch (err2) {}
    });
    async function loadStatOnly() {
      const data = await API.get('/enrollments', { params: { courseId: +sel.value, page: 1, size: 100 } });
      const scored = data.list.filter(e => e.score !== null);
      const avg = scored.length ? (scored.reduce((a, e) => a + e.score, 0) / scored.length).toFixed(1) : '-';
      container.querySelector('#scoreStat').textContent = `选课 ${data.list.length} 人 · 已录分 ${scored.length} 人 · 平均分 ${avg}`;
    }
    loadScores();
  }

  /* ================= 管理员：选课记录总览 ================= */
  async function renderAdminOverview(container) {
    container.innerHTML = `
      <div class="page-header">
        <div><h2>选课记录总览</h2><div class="desc">全量选课数据查询，支持按学生 / 课程检索</div></div>
      </div>
      <div class="card card-pad">
        <div class="table-toolbar">
          <div class="search-box">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>
            <input class="form-control" id="enrKw" placeholder="搜索学生姓名 / 学号 / 课程名…" style="width:260px;padding-left:34px">
          </div>
          <button class="btn btn-ghost btn-sm" id="enrSearch">查询</button>
        </div>
        <div id="enrTable"></div>
      </div>`;

    const state = { page: 1, size: 10, keyword: '' };
    async function load() {
      const box = container.querySelector('#enrTable');
      box.innerHTML = '<div class="loading-box"><span class="skeleton" style="width:50%;height:16px"></span></div>';
      const data = await API.get('/enrollments', { params: { page: state.page, size: state.size, keyword: state.keyword } });
      if (!data.list.length) { box.innerHTML = '<div class="empty"><p>暂无选课记录</p></div>'; return; }
      const pages = Math.max(1, Math.ceil(data.total / state.size));
      box.innerHTML = `<div class="table-wrap"><table class="data-table">
        <thead><tr><th>学生</th><th>课程</th><th>学分</th><th>成绩</th><th>选课时间</th></tr></thead>
        <tbody>${data.list.map(e => `
          <tr><td>${esc(e.studentName)}（${esc(e.studentNo)}）</td><td>${esc(e.courseName)}</td><td>${e.credits}</td>
          <td>${e.score === null ? '<span class="badge badge-gray">未出分</span>' : e.score < 60 ? `<span class="score-cell bad">${e.score}</span>` : `<b>${e.score}</b>`}</td>
          <td style="color:var(--text-3);font-size:12.5px">${esc(e.enrollTime)}</td></tr>`).join('')}
        </tbody></table></div>
        <div class="pagination">
          <span class="pg-info">共 ${data.total} 条</span>
          <button id="enrPrev" ${state.page <= 1 ? 'disabled' : ''}>‹</button>
          <span style="align-self:center;font-size:13px;color:var(--text-2)">${state.page} / ${pages}</span>
          <button id="enrNext" ${state.page >= pages ? 'disabled' : ''}>›</button>
        </div>`;
      const prev = box.querySelector('#enrPrev'), next = box.querySelector('#enrNext');
      if (prev) prev.addEventListener('click', () => { state.page--; load(); });
      if (next) next.addEventListener('click', () => { state.page++; load(); });
    }
    const doSearch = () => { state.keyword = container.querySelector('#enrKw').value.trim(); state.page = 1; load(); };
    container.querySelector('#enrSearch').addEventListener('click', doSearch);
    container.querySelector('#enrKw').addEventListener('keydown', e => { if (e.key === 'Enter') doSearch(); });
    load();
  }

  /* ================= 页面入口 ================= */
  function render(container, user) {
    if (user.role === 'STUDENT') return renderStudent(container, user);
    if (user.role === 'TEACHER') return renderScoreEntry(container, user);
    /* ADMIN：上下两段 */
    return (async () => {
      container.innerHTML = '<div id="enrWrap"></div><div id="scoreWrap" style="margin-top:22px"></div>';
      await Promise.all([
        renderAdminOverview(container.querySelector('#enrWrap')),
        renderScoreEntry(container.querySelector('#scoreWrap')),
      ]);
    })();
  }

  window.Pages = window.Pages || {};
  window.Pages.enrollment = { render };
})();
