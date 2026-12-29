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
  const CATEGORIES = ['通识必修', '学科基础', '专业核心', '专业选修', '实践环节'];
  const CAT_BADGE = {
    '通识必修': 'badge-brand',
    '学科基础': 'badge-info',
    '专业核心': 'badge-success',
    '专业选修': 'badge-warning',
    '实践环节': 'badge-danger',
  };
  const catBadge = c => `<span class="badge ${CAT_BADGE[c] || 'badge-gray'}">${esc(c || '未分类')}</span>`;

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
        <div><h2>选课中心</h2><div class="desc">2026-2027 第一学期 · 按课程分类浏览，或按培养方案模块规划选课</div></div>
      </div>
      <div class="card card-pad" style="margin-bottom:16px">
        <div class="table-toolbar" style="margin-bottom:0">
          <button class="btn btn-ghost btn-sm" data-tab="all">全部可选课程</button>
          <button class="btn btn-ghost btn-sm" data-tab="plan">按培养方案选课</button>
          <button class="btn btn-ghost btn-sm" data-tab="mine">我的已选（<span id="mineCount">0</span>）</button>
          <div class="spacer"></div>
          <span style="font-size:12.5px;color:var(--text-3)">已选学分：<b id="pickedCredits" style="color:var(--brand-600)">0</b></span>
        </div>
      </div>
      <div id="stuBody"></div>`;

    const body = container.querySelector('#stuBody');
    let tab = 'all';
    let categoryFilter = '';

    async function loadMine() {
      const data = await API.get('/enrollments', {
        params: { studentId: user.refId, status: 'NORMAL', page: 1, size: 100 }
      });
      return data.list;
    }

    function updateCounts(mine) {
      const mineCredits = mine.reduce((a, e) => a + (e.credits || 0), 0);
      container.querySelector('#mineCount').textContent = mine.length;
      container.querySelector('#pickedCredits').textContent = mineCredits;
    }

    async function renderAll(mine) {
      body.innerHTML = '<div class="loading-box"><span class="skeleton" style="width:50%;height:16px"></span></div>';
      const [courseData, activeMine] = await Promise.all([
        API.get('/courses', { params: { page: 1, size: 100, category: categoryFilter || undefined } }),
        Promise.resolve(mine || loadMine()),
      ]);
      const timeMap = await courseTimeMap(courseData.list.map(c => c.id));
      const mineIds = new Set(activeMine.map(e => e.courseId));
      updateCounts(activeMine);

      const filterBar = `<div class="card card-pad" style="margin-bottom:14px;display:flex;align-items:center;gap:10px;flex-wrap:wrap">
        <span style="font-size:13px;color:var(--text-2)">课程分类：</span>
        <select class="form-select" id="catFilter" style="width:180px">
          <option value="">全部分类（${courseData.total}）</option>
          ${CATEGORIES.map(c => `<option value="${c}" ${categoryFilter === c ? 'selected' : ''}>${c}</option>`).join('')}
        </select>
        <button class="btn btn-ghost btn-sm" id="catFilterPlan">按培养方案选课 →</button>
      </div>`;
      const open = courseData.list.filter(c => c.status === 'OPEN');
      body.innerHTML = filterBar + (open.length ? `<div class="course-grid">${open.map(c => {
        const picked = mineIds.has(c.id);
        const pct = c.capacity ? Math.min(100, Math.round(c.enrolled / c.capacity * 100)) : 0;
        return `
        <div class="course-card card ${picked ? 'picked' : ''}">
          <div class="cc-top">
            <div><h3>${esc(c.name)}</h3><div class="cc-code">${esc(c.courseCode)} · ${c.credits} 学分</div></div>
            <div style="display:flex;gap:5px;flex-wrap:wrap;justify-content:flex-end">
              ${catBadge(c.category)}
              ${picked ? '<span class="badge badge-success">已选</span>' : (pct >= 80 ? '<span class="cc-tag hot">热门</span>' : '')}
            </div>
          </div>
          <div class="cc-teacher">
            <span class="cc-teacher-avatar">${esc((c.teacherName || '师').slice(-1))}</span>
            ${esc(c.teacherName)}
          </div>
          <div class="cc-sched">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="5" width="18" height="16" rx="2"/><path d="M16 3v4M8 3v4M3 10h18"/></svg>
            ${fmtSched(timeMap[c.id])}
          </div>
          <div>
            <div class="capacity-bar ${pct >= 100 ? 'full' : ''}"><i style="width:${pct}%"></i></div>
            <div class="capacity-text" style="margin-top:4px;display:flex;justify-content:space-between;align-items:center">
              <span>已选 ${c.enrolled}/${c.capacity} 人${c.remaining <= 5 ? ' · <span style="color:var(--danger)">名额紧张</span>' : ''}</span>
              <span class="cc-pct">${pct}%</span>
            </div>
          </div>
          <div class="cc-foot">
            <span class="badge badge-brand">2026-2027-1</span>
            <button class="btn ${picked ? 'btn-ghost' : 'btn-primary'} btn-sm" data-pick="${c.id}" ${picked ? 'disabled' : ''}>
              ${picked ? '已选上' : '选 课'}
            </button>
          </div>
        </div>`;
      }).join('')}</div>`
      : '<div class="card"><div class="empty"><p>暂无可选课程</p></div></div>');
      const sel = body.querySelector('#catFilter');
      if (sel) sel.addEventListener('change', () => { categoryFilter = sel.value; renderAll(activeMine); });
      const planBtn = body.querySelector('#catFilterPlan');
      if (planBtn) planBtn.addEventListener('click', () => container.querySelector('[data-tab="plan"]').click());
    }

    async function renderMine(mine) {
      body.innerHTML = '<div class="loading-box"><span class="skeleton" style="width:50%;height:16px"></span></div>';
      const activeMine = mine || await loadMine();
      updateCounts(activeMine);
      if (!activeMine.length) {
        body.innerHTML = '<div class="card"><div class="empty"><p>还没有选课记录，去「全部可选课程」看看吧</p></div></div>';
        return;
      }
      const timeMap = await courseTimeMap(activeMine.map(e => e.courseId));
      body.innerHTML = `<div class="card card-pad"><div class="table-wrap"><table class="data-table">
        <thead><tr><th>课程代码</th><th>课程名称</th><th>分类</th><th>学分</th><th>上课时间</th><th>任课教师</th><th>成绩</th><th>选课时间</th><th>操作</th></tr></thead>
        <tbody>${activeMine.map(e => `
          <tr>
            <td>${esc(e.courseCode)}</td><td>${esc(e.courseName)}</td><td>${catBadge(e.category)}</td><td>${e.credits}</td>
            <td style="font-size:12.5px">${fmtSched(timeMap[e.courseId])}</td>
            <td>${esc(e.teacherName)}</td>
            <td>${e.score === null ? '<span class="badge badge-gray">未出分</span>' : (e.score < 60 ? `<span class="score-cell bad">${e.score}</span>` : `<b>${e.score}</b>`)}</td>
            <td style="color:var(--text-3);font-size:12.5px">${esc(e.enrollTime)}</td>
            <td>${e.score === null
              ? `<button class="btn btn-danger btn-sm" data-drop="${e.id}" data-course-id="${e.courseId}" data-name="${esc(e.courseName)}">退选</button>`
              : '<span style="font-size:12px;color:var(--text-3)">已出分不可退</span>'}</td>
          </tr>`).join('')}
        </tbody></table></div></div>`;
    }

    let planCache = null;

    async function renderPlan() {
      body.innerHTML = '<div class="loading-box"><span class="skeleton" style="width:50%;height:16px"></span></div>';
      const plan = await API.get('/curriculum/plans', { params: { studentId: user.refId } });
      planCache = plan;
      const allCandidates = plan.modules.flatMap(m => m.candidates);
      const timeMap = await courseTimeMap(allCandidates.map(c => c.courseId));
      const statusBadge = {
        COMPLETED: '<span class="badge badge-success">已达标</span>',
        IN_PROGRESS: '<span class="badge badge-brand">进行中</span>',
        NOT_STARTED: '<span class="badge badge-gray">未开始</span>',
      };
      body.innerHTML = `
        <div class="card card-pad plan-overview">
          <div class="po-top">
            <div>
              <h3>2026 级计算机科学与技术 · 培养方案</h3>
              <div class="desc">按五大模块修满 ${plan.requiredCredits} 学分；「已修学分」仅统计及格课程，「已选学分」包含在读未出分课程。</div>
            </div>
            <div class="po-stats">
              <div><b>${plan.requiredCredits}</b><span>要求学分</span></div>
              <div><b>${plan.earnedCredits}</b><span>已修学分</span></div>
              <div><b>${plan.selectedCredits}</b><span>已选学分</span></div>
              <div><b>${plan.completionRate}%</b><span>完成度</span></div>
            </div>
          </div>
          <div class="plan-bar"><i style="width:${plan.completionRate}%"></i></div>
        </div>
        <div class="plan-grid">
          ${plan.modules.map(m => `
            <div class="card card-pad plan-module">
              <div class="pm-head">
                <div>
                  <h3>${esc(m.category)}
                    <span class="badge ${m.isRequired ? 'badge-danger' : 'badge-gray'}">${m.isRequired ? '必修模块' : '选修模块'}</span>
                  </h3>
                  <div class="pm-desc">${esc(m.description || '')}</div>
                </div>
                ${statusBadge[m.status] || ''}
              </div>
              <div class="pm-meta">
                要求 <b>${m.requiredCredits}</b> 学分 · 已修 <b>${m.earnedCredits}</b> · 已选 <b>${m.selectedCredits}</b>
                ${m.gapCredits > 0
                  ? `· 还差 <b style="color:var(--danger)">${m.gapCredits}</b> 学分`
                  : '· <span style="color:#047857;font-weight:600">学分已修满</span>'}
              </div>
              <div class="plan-bar"><i style="width:${m.progress}%"></i></div>
              <div class="pm-actions">
                <span style="font-size:12px;color:var(--text-3)">建议至少修读 ${m.minCourses} 门 · 开放待选 ${m.candidates.length} 门</span>
                ${m.gapCredits > 0 && m.candidates.length
                  ? `<button class="btn btn-ghost btn-sm" data-auto-pick="${esc(m.category)}">按方案补齐学分</button>` : ''}
              </div>
              <div class="pm-courses">
                ${m.candidates.length ? m.candidates.map(c => `
                  <div class="pm-course">
                    <div class="pm-course-info">
                      <div><b>${esc(c.courseName)}</b> <span class="badge badge-gray">${c.credits} 学分</span></div>
                      <div class="pm-course-sub">${esc(c.courseCode)} · ${esc(c.teacherName || '')} · 余 ${c.remaining}/${c.capacity} · ${fmtSched(timeMap[c.courseId])}</div>
                    </div>
                    <button class="btn btn-primary btn-sm" data-pick="${c.courseId}">选课</button>
                  </div>`).join('') : '<div class="pm-empty">该模块暂无可继续选报的开放课程</div>'}
              </div>
            </div>`).join('')}
        </div>`;
    }

    async function autoPickModule(category) {
      if (!planCache) return;
      const m = planCache.modules.find(x => x.category === category);
      if (!m) return;
      let gained = 0, ok = 0, failed = 0;
      for (const c of m.candidates) {
        if (gained >= m.gapCredits) break;
        try {
          await API.post('/enrollments', { studentId: user.refId, courseId: c.courseId });
          gained += Number(c.credits || 0);
          ok++;
        } catch (err) {
          failed++;
        }
      }
      API.toast(ok
        ? `已按方案选入 ${ok} 门课（${gained} 学分）${failed ? `，${failed} 门因冲突跳过` : ''}`
        : '暂无可补选课程，或候选课程均存在时间/容量冲突', ok ? 'success' : 'error');
      await refresh();
    }

    async function refresh() {
      const mine = await loadMine();
      updateCounts(mine);
      if (tab === 'all') await renderAll(mine);
      else if (tab === 'plan') await renderPlan();
      else await renderMine(mine);
    }

    container.querySelectorAll('[data-tab]').forEach(b => b.addEventListener('click', () => {
      tab = b.dataset.tab;
      container.querySelectorAll('[data-tab]').forEach(x => x.classList.toggle('btn-primary', x === b));
      container.querySelectorAll('[data-tab]').forEach(x => x.classList.toggle('btn-ghost', x !== b));
      refresh();
    }));

    body.addEventListener('click', async e => {
      const auto = e.target.closest('[data-auto-pick]');
      if (auto) {
        auto.disabled = true;
        auto.innerHTML = '<span class="spinner"></span> 按方案选课中…';
        try { await autoPickModule(auto.dataset.autoPick); }
        finally { auto.disabled = false; }
        return;
      }
      const pick = e.target.closest('[data-pick]');
      if (pick) {
        pick.disabled = true;
        pick.innerHTML = '<span class="spinner"></span>';
        try {
          await API.post('/enrollments', { studentId: user.refId, courseId: +pick.dataset.pick });
          API.toast('选课成功');
          await refresh();
        } catch (err) {
          pick.disabled = false;
          pick.textContent = '选 课';
        }
        return;
      }
      const drop = e.target.closest('[data-drop]');
      if (drop && confirm(`确定退选「${drop.dataset.name}」吗？`)) {
        drop.disabled = true;
        drop.innerHTML = '<span class="spinner"></span>';
        const row = drop.closest('tr');
        const courseId = drop.dataset.courseId;
        try {
          await API.del('/enrollments/' + drop.dataset.drop);
          const finish = async () => {
            API.toast('退选成功，课表与名额已同步更新', 'success', courseId ? {
              label: '撤销退选',
              onClick: async () => {
                try {
                  await API.post('/enrollments', { studentId: user.refId, courseId: +courseId });
                  API.toast('已重新插入该课程', 'success');
                  await refresh();
                } catch (e3) {}
              }
            } : null);
            await refresh();
          };
          if (window.FX) FX.remove(row, finish); else await finish();
        } catch (e2) {
          drop.disabled = false;
          drop.textContent = '退选';
        }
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
      courses = data.list.filter(c => c.teacherId === user.refId);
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
      const data = await API.get('/enrollments', { params: { courseId, status: 'NORMAL', page: 1, size: 100 } });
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
      const data = await API.get('/enrollments', { params: { courseId: +sel.value, status: 'NORMAL', page: 1, size: 100 } });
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
          <label style="font-size:12.5px;color:var(--text-2);display:flex;align-items:center;gap:6px;cursor:pointer">
            <input type="checkbox" id="enrWithdrawn"> 显示已退选记录
          </label>
        </div>
        <div id="enrTable"></div>
      </div>`;

    const state = { page: 1, size: 10, keyword: '', showWithdrawn: false };
    async function load() {
      const box = container.querySelector('#enrTable');
      box.innerHTML = '<div class="loading-box"><span class="skeleton" style="width:50%;height:16px"></span></div>';
      const params = { page: state.page, size: state.size, keyword: state.keyword };
      if (!state.showWithdrawn) params.status = 'NORMAL';
      const data = await API.get('/enrollments', { params });
      if (!data.list.length) { box.innerHTML = '<div class="empty"><p>暂无选课记录</p></div>'; return; }
      const pages = Math.max(1, Math.ceil(data.total / state.size));
      box.innerHTML = `<div class="table-wrap"><table class="data-table">
        <thead><tr><th>学生</th><th>课程</th><th>学分</th><th>状态</th><th>成绩</th><th>选课时间</th></tr></thead>
        <tbody>${data.list.map(e => `
          <tr><td>${esc(e.studentName)}（${esc(e.studentNo)}）</td><td>${esc(e.courseName)}</td><td>${e.credits}</td>
          <td>${e.status === 'WITHDRAWN' ? '<span class="badge badge-danger">已退选</span>' : '<span class="badge badge-success">有效</span>'}</td>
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
    container.querySelector('#enrWithdrawn').addEventListener('change', e => {
      state.showWithdrawn = e.target.checked;
      state.page = 1;
      load();
    });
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
        renderScoreEntry(container.querySelector('#scoreWrap'), user),
      ]);
    })();
  }

  window.Pages = window.Pages || {};
  window.Pages.enrollment = { render };
})();
