/**
 * schedule.js — 课表与智能排课 [F 维护]
 *
 * 视图：
 *   STUDENT / TEACHER  只读个人课表（按 token 关联身份查询）
 *   ADMIN              全量课表 + 手动排课 + 自动排课 + 三重冲突高亮
 *
 * 网格：CSS Grid 7 天 × 12 节，课程块按 (weekday, start-end) 跨行放置；
 * 冲突（教师/教室/时间重叠）课程块红色高亮脉动。
 */
(function () {
  'use strict';
  const esc = s => String(s === null || s === undefined ? '' : s)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

  const DAYS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'];
  const SECTION_TIMES = ['08:00', '08:55', '10:10', '11:05', '14:00', '14:55', '16:10', '17:05', '18:30', '19:25', '20:20', '21:15'];
  const SECTION_ENDS = ['08:45', '09:40', '10:55', '11:50', '14:45', '15:40', '16:55', '17:50', '19:15', '20:10', '21:05', '22:00'];
  // 连堂时段：一节课（如 1-2 节）在网格中只占一行、一个完整块，不再拆成两段
  const SLOTS = [
    { start: 1, end: 2 }, { start: 3, end: 4 }, { start: 5, end: 6 },
    { start: 7, end: 8 }, { start: 9, end: 10 }, { start: 11, end: 12 },
  ];

  function slotOf(section) {
    return Math.min(SLOTS.length - 1, Math.max(0, Math.ceil((section || 1) / 2) - 1));
  }

  function sectionRange(start, end) {
    const from = SECTION_TIMES[start - 1] || '';
    const to = SECTION_ENDS[end - 1] || '';
    return from && to ? `${from}-${to}` : `第${start}-${end}节`;
  }

  function scheduleTime(sv) {
    return `周${'一二三四五六日'[sv.weekday - 1]} 第${sv.startSection}-${sv.endSection}节 ${sectionRange(sv.startSection, sv.endSection)}`;
  }

  function overlaps(a1, a2, b1, b2) { return a1 <= b2 && b1 <= a2; }

  /* 前端冲突标注：对同一 (weekday, 节次重叠) 的条目检查教师 / 教室 */
  function markConflicts(list) {
    list.forEach(a => a._conflicts = []);
    for (let i = 0; i < list.length; i++) {
      for (let j = i + 1; j < list.length; j++) {
        const a = list[i], b = list[j];
        if (a.weekday !== b.weekday) continue;
        if (!overlaps(a.startSection, a.endSection, b.startSection, b.endSection)) continue;
        if (a.teacherId === b.teacherId) {
          a._conflicts.push(`教师「${a.teacherName}」冲突`);
          b._conflicts.push(`教师「${b.teacherName}」冲突`);
        }
        if (a.classroom === b.classroom) {
          a._conflicts.push(`教室「${a.classroom}」占用冲突`);
          b._conflicts.push(`教室「${b.classroom}」占用冲突`);
        }
      }
    }
    return list;
  }

  function renderGrid(container, list, isAdmin) {
    if (!list.length) {
      container.innerHTML = '<div class="card"><div class="empty"><p>暂无课表数据</p></div></div>';
      return;
    }
    const sorted = [...list].sort((a, b) =>
      a.weekday - b.weekday || a.startSection - b.startSection || a.id - b.id);

    // 按（星期，连堂时段）分组：同一时段的多门课并列展示，不再互相覆盖
    const groups = new Map();
    sorted.forEach((sv, idx) => {
      const slot = slotOf(sv.startSection);
      const span = Math.max(1, slotOf(sv.endSection) - slot + 1);
      const key = `${sv.weekday}:${slot}`;
      if (!groups.has(key)) groups.set(key, { weekday: sv.weekday, slot, span: 1, items: [] });
      const g = groups.get(key);
      g.span = Math.max(g.span, span);
      g.items.push({ sv, idx });
    });

    function blockHtml(sv, idx, compact) {
      const colorCls = 'cb-' + (sv.courseId % 12);
      const conflict = sv._conflicts.length;
      const timeText = sv.startSection === sv.endSection
        ? `第${sv.startSection}节 ${SECTION_TIMES[sv.startSection - 1] || ''}`
        : `第${sv.startSection}-${sv.endSection}节 ${sectionRange(sv.startSection, sv.endSection)}`;
      const title = `${sv.courseName}（${sv.courseCode || ''}）\n${scheduleTime(sv)}\n${sv.weekRange || '1-16'}周 · ${sv.teacherName} · ${sv.classroom}${conflict ? '\n⚠ ' + sv._conflicts.join('；') : ''}`;
      const delay = `--fx-delay:${Math.min(idx * 38, 280)}ms`;
      if (compact) {
        return `<div class="course-block compact ${colorCls} ${conflict ? 'cb-conflict' : ''}"
          style="${delay}" title="${esc(title)}" data-sid="${sv.id}">
          <b>${esc(sv.courseName)}</b><span class="cb-time">${esc(timeText)}</span>
          <span class="cb-meta">${esc(sv.classroom)} · ${esc(sv.teacherName)}${conflict ? ' · ⚠冲突' : ''}</span>
        </div>`;
      }
      return `<div class="course-block ${colorCls} ${conflict ? 'cb-conflict' : ''}"
        style="grid-column:${sv.weekday + 1};grid-row:${slotOf(sv.startSection) + 2} / span ${Math.max(1, slotOf(sv.endSection) - slotOf(sv.startSection) + 1)};${delay}"
        title="${esc(title)}" data-sid="${sv.id}">
        <b>${esc(sv.courseName)}</b>
        ${sv.category ? `<div class="cb-cat">${esc(sv.category)}</div>` : ''}
        <div class="cb-time">${esc(timeText)}</div>
        <div class="cb-meta">${esc(sv.classroom)} · ${esc(sv.teacherName)}</div>
        <div class="cb-meta">${esc(sv.weekRange || '1-16')}周${conflict ? ' · ⚠冲突' : ''}</div>
      </div>`;
    }

    const MAX_VISIBLE = 3;
    const blocks = [...groups.values()].map(g => {
      const pos = `grid-column:${g.weekday + 1};grid-row:${g.slot + 2} / span ${g.span}`;
      if (g.items.length === 1) {
        return blockHtml(g.items[0].sv, g.items[0].idx, false);
      }
      const visible = g.items.slice(0, MAX_VISIBLE);
      const rest = g.items.slice(MAX_VISIBLE);
      const key = `${g.weekday}:${g.slot}`;
      return `<div class="sg-group" style="${pos}">
        ${visible.map(x => blockHtml(x.sv, x.idx, true)).join('')}
        ${rest.map(x => blockHtml(x.sv, x.idx, true).replace('class="course-block compact', 'class="course-block compact sg-extra')).join('')}
        ${rest.length ? `<button type="button" class="sg-more" data-more="${key}">+${rest.length} 门，展开全部</button>` : ''}
      </div>`;
    }).join('');

    const rows = sorted.map(sv => `
      <tr class="${sv._conflicts.length ? 'row-conflict' : ''}">
        <td><b>${esc(sv.courseName)}</b><div style="font-size:11.5px;color:var(--text-3)">${esc(sv.courseCode || '')} · ${sv.credits ?? ''} 学分</div></td>
        <td>${sv.category ? `<span class="badge badge-gray">${esc(sv.category)}</span>` : '—'}</td>
        <td>${esc(scheduleTime(sv))}</td>
        <td>${esc(sv.weekRange || '1-16')} 周</td>
        <td>${esc(sv.classroom)}</td>
        <td>${esc(sv.teacherName)}</td>
        <td>${sv._conflicts.length ? `<span class="badge badge-danger">${esc(sv._conflicts.join('；'))}</span>` : '<span class="badge badge-success">正常</span>'}</td>
        ${isAdmin ? `<td><button class="btn btn-danger btn-sm" data-del-sid="${sv.id}">删除</button></td>` : ''}
      </tr>`).join('');

    const courseCount = new Set(sorted.map(s => s.courseId)).size;
    const sectionCount = sorted.reduce((a, s) => a + (s.endSection - s.startSection + 1), 0);
    const conflictCount = sorted.filter(s => s._conflicts.length).length;
    const summary = `<div class="schedule-summary">
      <div class="mini"><i class="dot"></i><div><b>${sorted.length}</b> <span>排课节次</span></div></div>
      <div class="mini"><i class="dot"></i><div><b>${courseCount}</b> <span>涉及课程</span></div></div>
      <div class="mini"><i class="dot"></i><div><b>${sectionCount}</b> <span>周课时</span></div></div>
      <div class="mini ${conflictCount ? 'warn' : ''}"><i class="dot"></i><div><b>${conflictCount}</b> <span>冲突条目${conflictCount ? '（需处理）' : ''}</span></div></div>
    </div>`;

    container.innerHTML = `${summary}<div class="card card-pad schedule-main">
      <div class="schedule-wrap"><div class="schedule-grid">
        <div class="sg-head sg-corner" style="grid-column:1;grid-row:1">节次 / 时间</div>
        ${DAYS.map((d, i) => `<div class="sg-head" style="grid-column:${i + 2};grid-row:1">${d}</div>`).join('')}
        ${SLOTS.map((s, si) => `
          <div class="sg-time" title="第 ${s.start}-${s.end} 节 ${sectionRange(s.start, s.end)}" style="grid-column:1;grid-row:${si + 2}">
            <b>第${s.start}-${s.end}节</b><span>${sectionRange(s.start, s.end)}</span>
          </div>
          ${DAYS.map((_, d) => `<div class="sg-cell" style="grid-column:${d + 2};grid-row:${si + 2}"></div>`).join('')}
        `).join('')}
        ${blocks}
      </div></div>
      <div class="legend">
        <span><i style="background:linear-gradient(135deg,#6366f1,#818cf8)"></i>一节课为一个连堂整块，块内显示课程与具体时间</span>
        <span><i style="background:transparent;border:2px solid var(--danger)"></i>冲突课程（悬停查看详情）</span>
      </div>
      <div class="schedule-list-inline">
        <div class="card-title">课程时间表（共 ${sorted.length} 节）</div>
        <div class="table-wrap"><table class="data-table">
          <thead><tr><th>课程</th><th>分类</th><th>上课时间</th><th>周次</th><th>教室</th><th>教师</th><th>状态</th>${isAdmin ? '<th>操作</th>' : ''}</tr></thead>
          <tbody>${rows}</tbody>
        </table></div>
      </div>
    </div>`;
  }

  /* ---------------- 管理员：手动排课弹窗 ---------------- */
  async function openAddSchedule(refresh) {
    const [courseData, coursesErr] = await API.get('/courses', { params: { page: 1, size: 100 } })
      .then(d => [d, null]).catch(e => [null, e]);
    if (!courseData) return;

    const mask = document.createElement('div');
    mask.className = 'modal-mask';
    mask.innerHTML = `
      <div class="modal">
        <div class="modal-head"><h3>手动排课</h3><button class="modal-close" data-close>✕</button></div>
        <div class="modal-body"><form id="schForm"><div class="form-grid">
          <div class="form-item span-2"><label><span class="req">*</span>课程</label>
            <select class="form-select" name="courseId">
              ${courseData.list.map(c => `<option value="${c.id}">${esc(c.name)}（${esc(c.courseCode)} · ${esc(c.teacherName)}）</option>`).join('')}
            </select></div>
          <div class="form-item"><label><span class="req">*</span>星期</label>
            <select class="form-select" name="weekday">
              ${DAYS.map((d, i) => `<option value="${i + 1}">${d}</option>`).join('')}
            </select></div>
          <div class="form-item"><label><span class="req">*</span>教室</label>
            <input class="form-control" name="classroom" placeholder="如 教 306" required></div>
          <div class="form-item"><label><span class="req">*</span>开始节次</label>
            <select class="form-select" name="startSection">
              ${Array.from({ length: 12 }, (_, i) => `<option value="${i + 1}" ${i === 0 ? 'selected' : ''}>第 ${i + 1} 节</option>`).join('')}
            </select></div>
          <div class="form-item"><label><span class="req">*</span>结束节次</label>
            <select class="form-select" name="endSection">
              ${Array.from({ length: 12 }, (_, i) => `<option value="${i + 1}" ${i === 1 ? 'selected' : ''}>第 ${i + 1} 节</option>`).join('')}
            </select></div>
          <div class="form-item span-2"><label>周次范围</label>
            <input class="form-control" name="weekRange" value="1-16"></div>
        </div></form></div>
        <div class="modal-foot">
          <button class="btn btn-ghost" data-close>取消</button>
          <button class="btn btn-primary" id="schSave">保存</button>
        </div>
      </div>`;
    document.body.appendChild(mask);
    const close = () => mask.remove();
    mask.addEventListener('click', e => { if (e.target === mask || e.target.closest('[data-close]')) close(); });

    mask.querySelector('#schSave').addEventListener('click', async () => {
      const fd = new FormData(mask.querySelector('#schForm'));
      const body = {
        courseId: +fd.get('courseId'),
        weekday: +fd.get('weekday'),
        startSection: +fd.get('startSection'),
        endSection: +fd.get('endSection'),
        weekRange: fd.get('weekRange') || '1-16',
        classroom: (fd.get('classroom') || '').trim(),
      };
      if (body.endSection < body.startSection) { API.toast('结束节次不能小于开始节次', 'error'); return; }
      if (!body.classroom) { API.toast('请填写教室', 'error'); return; }
      try {
        await API.post('/schedule', body);
        close();
        refresh();
      } catch (err) {
        if (err.code === 409 && Array.isArray(err.data)) {
          const box = mask.querySelector('.modal-body');
          let warn = box.querySelector('.conflict-warn');
          if (!warn) {
            warn = document.createElement('div');
            warn.className = 'conflict-warn';
            warn.style.cssText = 'margin-top:12px;padding:10px 14px;border-radius:8px;background:var(--danger-bg);color:#b91c1c;font-size:12.5px;line-height:1.9';
            box.appendChild(warn);
          }
          warn.innerHTML = '<b>排课冲突，保存失败：</b><br>' + err.data.map(c => '· ' + esc(c.message)).join('<br>');
        }
      }
    });
  }

  /* ---------------- 管理员：自动排课 ---------------- */
  async function runAutoSchedule(container, refresh, clear) {
    const btn = container.querySelector('#autoBtn');
    btn.disabled = true;
    btn.innerHTML = '<span class="spinner"></span> 排课中…';
    try {
      const result = await API.post('/schedule/auto', {}, { params: { clear } });
      const panel = container.querySelector('#autoResult');
      panel.style.display = 'block';
      panel.innerHTML = `
        <div class="card card-pad" style="margin-bottom:16px">
          <div class="card-title">自动排课结果 <span class="badge badge-gray" style="font-weight:500">加权评分算法 ${esc(result.algorithm || '')}</span></div>
          <div style="display:flex;gap:14px;flex-wrap:wrap;font-size:13px;margin-bottom:10px">
            <span class="badge badge-success">成功 ${result.assigned.length} 条</span>
            <span class="badge ${result.failed.length ? 'badge-warning' : 'badge-gray'}">失败 ${result.failed.length} 门</span>
            <span class="badge ${result.conflicts.length ? 'badge-danger' : 'badge-gray'}">冲突 ${result.conflicts.length} 处</span>
            ${result.avgScore != null ? `<span class="badge badge-gray">平均评分 ${result.avgScore}</span>` : ''}
          </div>
          ${result.assigned.length ? `<div style="font-size:12.5px;color:var(--text-2);line-height:1.9">
            ${result.assigned.slice(0, 10).map(a => `<div class="auto-row"><b>《${esc(a.courseName)}》</b> 周${'一二三四五六日'[a.weekday - 1]} ${a.startSection}-${a.endSection}节 · ${esc(a.classroom)}
              ${a.score != null ? `<span class="auto-score">${a.score} 分</span>` : ''}
              ${a.reason ? `<div class="auto-reason">${esc(a.reason.replace(/^.*?评分最高 \d+：/, ''))}</div>` : ''}</div>`).join('')}
            ${result.assigned.length > 10 ? `<div style="color:var(--text-3)">…共 ${result.assigned.length} 条，已全部写入课表</div>` : ''}
          </div>` : ''}
          ${result.failed.length ? `<div style="font-size:12.5px;color:#b45309;line-height:2;margin-top:6px">
            ${result.failed.map(f => `· 《${esc(f.courseName)}》：${esc(f.reason)}`).join('<br>')}</div>` : ''}
        </div>`;
      refresh();
    } finally {
      btn.disabled = false;
      btn.innerHTML = '<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M18.4 5.6l-2.1 2.1M7.7 16.3l-2.1 2.1"/><circle cx="12" cy="12" r="3.2"/></svg> 自动排课';
    }
  }

  /* ---------------- 页面入口 ---------------- */
  async function render(container, user) {
    const isAdmin = user.role === 'ADMIN';
    const viewTitle = user.role === 'STUDENT' ? '我的课表' : user.role === 'TEACHER' ? '我的授课课表' : '全校课表总览';

    container.innerHTML = `
      <div class="page-header">
        <div><h2>课表与排课</h2><div class="desc">${viewTitle} · 2026-2027 第一学期（1-16 周）</div></div>
        <div class="page-actions">
          <button class="btn btn-ghost btn-sm" id="toggleViewBtn">仅看列表</button>
          ${isAdmin ? `
          <button class="btn btn-ghost" id="autoBtn"></button>
          <button class="btn btn-ghost" id="autoClearBtn">清空并重排</button>
          <button class="btn btn-primary" id="addSchBtn">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4"><path d="M12 5v14M5 12h14"/></svg>
            手动排课
          </button>` : ''}
        </div>
      </div>
      <div id="autoResult" style="display:none"></div>
      <div id="schGrid"><div class="loading-box"><span class="skeleton" style="width:60%;height:16px"></span></div></div>`;

    async function refresh() {
      const grid = container.querySelector('#schGrid');
      const params = {};
      if (user.role === 'STUDENT') params.studentId = user.refId;
      if (user.role === 'TEACHER') params.teacherId = user.refId;
      try {
        const list = await API.get('/schedule', { params });
        markConflicts(list);
        renderGrid(grid, list, isAdmin);
        if (listOnly) {
          const wrap = grid.querySelector('.schedule-wrap');
          const legend = grid.querySelector('.legend');
          if (wrap) wrap.style.display = 'none';
          if (legend) legend.style.display = 'none';
        }
      } catch (e) {
        grid.innerHTML = `<div class="card"><div class="empty"><p>课表加载失败：${esc(e.message)}</p></div></div>`;
      }
    }

    container.querySelector('#schGrid').addEventListener('click', e => {
      const more = e.target.closest('[data-more]');
      if (!more) return;
      const group = more.closest('.sg-group');
      const expanded = group.classList.toggle('expanded');
      const rest = group.querySelectorAll('.sg-extra').length;
      more.textContent = expanded ? '收起' : `+${rest} 门，展开全部`;
    });

    if (isAdmin) {
      const autoBtn = container.querySelector('#autoBtn');
      autoBtn.addEventListener('click', () => runAutoSchedule(container, refresh, false));
      container.querySelector('#autoClearBtn').addEventListener('click', () => {
        if (confirm('将清空 2026-2027 第一学期全部课表并重新排课，是否继续？')) {
          runAutoSchedule(container, refresh, true);
        }
      });
      container.querySelector('#addSchBtn').addEventListener('click', () => openAddSchedule(refresh));
      container.querySelector('#schGrid').addEventListener('click', async e => {
        const blk = e.target.closest('.course-block');
        const delBtn = e.target.closest('[data-del-sid]');
        const sid = delBtn ? delBtn.dataset.delSid : blk ? blk.dataset.sid : null;
        if (!sid) return;
        if (confirm('删除该排课条目？（删除后对应时段的课表将移除）')) {
          try {
            await API.del('/schedule/' + sid);
            API.toast('排课已删除');
            await refresh();
          } catch (e2) {}
        }
      });
      autoBtn.innerHTML = '<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M18.4 5.6l-2.1 2.1M7.7 16.3l-2.1 2.1"/><circle cx="12" cy="12" r="3.2"/></svg> 自动排课';
    }
    let listOnly = false;
    container.querySelector('#toggleViewBtn').addEventListener('click', e => {
      listOnly = !listOnly;
      e.target.textContent = listOnly ? '显示网格' : '仅看列表';
      const wrap = container.querySelector('.schedule-wrap');
      const legend = container.querySelector('.legend');
      if (wrap) wrap.style.display = listOnly ? 'none' : '';
      if (legend) legend.style.display = listOnly ? 'none' : '';
    });
    await refresh();
  }

  window.Pages = window.Pages || {};
  window.Pages.schedule = { render };
})();
