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

  function renderGrid(container, list) {
    if (!list.length) {
      container.innerHTML = '<div class="card"><div class="empty"><p>暂无课表数据</p></div></div>';
      return;
    }
    const blocks = list.map((sv, idx) => {
      const colorCls = 'cb-' + (sv.courseId % 12);
      const conflict = sv._conflicts.length;
      const title = `${sv.courseName}\n${sv.teacherName} · ${sv.classroom}\n周${'一二三四五六日'[sv.weekday - 1]} ${sv.startSection}-${sv.endSection}节${conflict ? '\n⚠ ' + sv._conflicts.join('；') : ''}`;
      return `<div class="course-block ${colorCls} ${conflict ? 'cb-conflict' : ''}"
        style="grid-column:${sv.weekday + 1};grid-row:${sv.startSection + 1} / ${sv.endSection + 2}"
        title="${esc(title)}" data-sid="${sv.id}">
        <b>${esc(sv.courseName)}</b>
        <div class="cb-meta">${esc(sv.classroom)}${conflict ? ' · ⚠冲突' : ''}</div>
      </div>`;
    }).join('');

    container.innerHTML = `<div class="card card-pad">
      <div class="schedule-wrap"><div class="schedule-grid">
        <div class="sg-head sg-corner">节次</div>
        ${DAYS.map(d => `<div class="sg-head">${d}</div>`).join('')}
        ${Array.from({ length: 12 }, (_, i) => `
          <div class="sg-time"><b>${i + 1}</b><span>${SECTION_TIMES[i] || ''}</span></div>
          ${DAYS.map((_, d) => `<div class="sg-cell" style="grid-column:${d + 2};grid-row:${i + 2}"></div>`).join('')}
        `).join('')}
        ${blocks}
      </div></div>
      <div class="legend">
        ${DAYS.map((d, i) => `<span><i class="cb-${i % 12}" style="background:linear-gradient(135deg,#6366f1,#818cf8)"></i>${d}</span>`).join('')}
        <span><i style="background:transparent;border:2px solid var(--danger)"></i>冲突课程（悬停查看详情）</span>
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
          <div class="card-title">自动排课结果</div>
          <div style="display:flex;gap:14px;flex-wrap:wrap;font-size:13px;margin-bottom:10px">
            <span class="badge badge-success">成功 ${result.assigned.length} 条</span>
            <span class="badge ${result.failed.length ? 'badge-warning' : 'badge-gray'}">失败 ${result.failed.length} 门</span>
            <span class="badge ${result.conflicts.length ? 'badge-danger' : 'badge-gray'}">冲突 ${result.conflicts.length} 处</span>
          </div>
          ${result.assigned.length ? `<div style="font-size:12.5px;color:var(--text-2);line-height:2">
            ${result.assigned.slice(0, 8).map(a => `· 《${esc(a.courseName)}》 周${'一二三四五六日'[a.weekday - 1]} ${a.startSection}-${a.endSection}节 ${esc(a.classroom)}`).join('<br>')}
            ${result.assigned.length > 8 ? `<br>…共 ${result.assigned.length} 条，已全部写入课表` : ''}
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
        ${isAdmin ? `<div class="page-actions">
          <button class="btn btn-ghost" id="autoBtn"></button>
          <button class="btn btn-ghost" id="autoClearBtn">清空并重排</button>
          <button class="btn btn-primary" id="addSchBtn">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4"><path d="M12 5v14M5 12h14"/></svg>
            手动排课
          </button>
        </div>` : ''}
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
        renderGrid(grid, list);
      } catch (e) {
        grid.innerHTML = `<div class="card"><div class="empty"><p>课表加载失败：${esc(e.message)}</p></div></div>`;
      }
    }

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
        if (!blk) return;
        if (confirm('删除该排课条目？（删除后对应时段的课表将移除）')) {
          try { await API.del('/schedule/' + blk.dataset.sid); refresh(); } catch (e2) {}
        }
      });
      autoBtn.innerHTML = '<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M18.4 5.6l-2.1 2.1M7.7 16.3l-2.1 2.1"/><circle cx="12" cy="12" r="3.2"/></svg> 自动排课';
    }
    await refresh();
  }

  window.Pages = window.Pages || {};
  window.Pages.schedule = { render };
})();
