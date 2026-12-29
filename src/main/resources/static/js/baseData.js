/**
 * baseData.js — 基础数据管理通用 CRUD 页 [F 维护]
 *
 * 通用模板：搜索 + 表格 + 分页 + 新增/编辑弹窗 + 删除确认。
 * 四个实体页（学生/教师/课程/班级）由 createCrudPage(config) 配置生成，
 * 增删改查对接 /api/students | /api/teachers | /api/courses | /api/classes。
 */
(function () {
  'use strict';

  const esc = s => String(s === null || s === undefined ? '' : s)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

  /* ---------------- 通用 CRUD 页面生成器 ---------------- */
  function createCrudPage(cfg) {
    const state = { page: 1, size: 10, keyword: '', loading: false, editing: null };

    async function fetchList() {
      return API.get(cfg.api, { params: { page: state.page, size: state.size, keyword: state.keyword } });
    }

    async function loadOptions() {
      for (const f of cfg.fields) {
        if (f.optionsApi && !f.options) {
          try {
            const data = await API.get(f.optionsApi, { params: { page: 1, size: 100 } });
            const list = Array.isArray(data) ? data : (data.list || []);
            f.options = list.map(x => ({ value: x[f.valueKey || 'id'], label: x[f.labelKey || 'name'] }));
          } catch (e) { f.options = []; }
        }
      }
    }

    function renderTable(rows) {
      if (!rows.length) {
        return `<div class="empty">
          <svg width="42" height="42" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.4"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5M8 11h6"/></svg>
          <p>暂无数据${state.keyword ? '（可尝试更换搜索词）' : ''}</p></div>`;
      }
      return `<div class="table-wrap"><table class="data-table">
        <thead><tr>${cfg.columns.map(c => `<th>${c.label}</th>`).join('')}<th style="width:130px">操作</th></tr></thead>
        <tbody>${rows.map(row => `
          <tr>
            ${cfg.columns.map(c => `<td>${c.render ? c.render(row) : esc(row[c.key])}</td>`).join('')}
            <td><div class="ops">
              <button class="btn btn-ghost btn-sm" data-act="edit" data-id="${row.id}">编辑</button>
              <button class="btn btn-danger btn-sm" data-act="del" data-id="${row.id}">删除</button>
            </div></td>
          </tr>`).join('')}
        </tbody>
      </table></div>`;
    }

    function renderPagination(total) {
      const pages = Math.max(1, Math.ceil(total / state.size));
      const cur = state.page;
      const nums = [];
      for (let p = Math.max(1, cur - 2); p <= Math.min(pages, cur + 2); p++) nums.push(p);
      return `<div class="pagination">
        <span class="pg-info">共 ${total} 条 · 第 ${cur}/${pages} 页</span>
        <button data-pg="prev" ${cur <= 1 ? 'disabled' : ''}>‹</button>
        ${nums.map(p => `<button data-pg="${p}" class="${p === cur ? 'cur' : ''}">${p}</button>`).join('')}
        <button data-pg="next" ${cur >= pages ? 'disabled' : ''}>›</button>
      </div>`;
    }

    function fieldHtml(f, value) {
      const v = value === undefined || value === null ? '' : value;
      if (f.type === 'select') {
        return `<select class="form-select" name="${f.name}">
          ${(f.options || []).map(o => `<option value="${esc(o.value)}" ${String(o.value) === String(v) ? 'selected' : ''}>${esc(o.label)}</option>`).join('')}
        </select>`;
      }
      return `<input class="form-control" name="${f.name}" type="${f.type || 'text'}"
        value="${esc(v)}" placeholder="${f.placeholder || '请输入' + f.label}" ${f.step ? `step="${f.step}"` : ''} ${f.type === 'number' ? 'min="0"' : ''}>`;
    }

    function openModal(row) {
      state.editing = row || null;
      const isEdit = !!row;
      const mask = document.createElement('div');
      mask.className = 'modal-mask';
      mask.innerHTML = `
        <div class="modal">
          <div class="modal-head"><h3>${isEdit ? '编辑' : '新增'}${cfg.entityName}</h3>
            <button class="modal-close" data-close>✕</button></div>
          <div class="modal-body"><form id="crudForm"><div class="form-grid">
            ${cfg.fields.map(f => `
              <div class="form-item ${f.span2 ? 'span-2' : ''}">
                <label>${f.required ? '<span class="req">*</span>' : ''}${f.label}</label>
                ${fieldHtml(f, row ? row[f.name] : f.default)}
              </div>`).join('')}
          </div></form></div>
          <div class="modal-foot">
            <button class="btn btn-ghost" data-close>取消</button>
            <button class="btn btn-primary" id="crudSave">保存</button>
          </div>
        </div>`;
      document.body.appendChild(mask);
      const close = () => mask.remove();
      mask.addEventListener('click', e => { if (e.target === mask || e.target.closest('[data-close]')) close(); });

      mask.querySelector('#crudSave').addEventListener('click', async () => {
        const body = {};
        let valid = true;
        cfg.fields.forEach(f => {
          const input = mask.querySelector(`[name="${f.name}"]`);
          const val = input.value.trim();
          if (f.required && !val) { valid = false; input.style.borderColor = 'var(--danger)'; return; }
          body[f.name] = f.type === 'number' ? (val === '' ? null : Number(val)) : val;
        });
        if (!valid) { API.toast('请填写必填项', 'error'); return; }
        const btn = mask.querySelector('#crudSave');
        btn.disabled = true; btn.innerHTML = '<span class="spinner"></span> 保存中';
        try {
          if (isEdit) await API.put(cfg.api + '/' + row.id, body);
          else await API.post(cfg.api, body);
          close();
          refresh();
        } catch (e) {
          btn.disabled = false; btn.textContent = '保存';
        }
      });
    }

    function openDelete(row) {
      const mask = document.createElement('div');
      mask.className = 'modal-mask';
      mask.innerHTML = `
        <div class="modal modal-sm">
          <div class="modal-head"><h3>删除确认</h3><button class="modal-close" data-close>✕</button></div>
          <div class="modal-body"><p style="line-height:1.8">确定删除${cfg.entityName}「<b>${esc(row[cfg.nameField || 'name'])}</b>」吗？<br><span style="color:var(--text-3);font-size:12.5px">删除后不可恢复；若存在关联数据将被拒绝。</span></p></div>
          <div class="modal-foot">
            <button class="btn btn-ghost" data-close>取消</button>
            <button class="btn btn-danger" id="delConfirm">确认删除</button>
          </div>
        </div>`;
      document.body.appendChild(mask);
      const close = () => mask.remove();
      mask.addEventListener('click', e => { if (e.target === mask || e.target.closest('[data-close]')) close(); });
      mask.querySelector('#delConfirm').addEventListener('click', async () => {
        try { await API.del(cfg.api + '/' + row.id); close(); refresh(); }
        catch (e) { close(); }
      });
    }

    async function refresh() {
      const box = document.getElementById(cfg.mountId + '-table');
      if (!box) return;
      box.innerHTML = '<div class="loading-box"><span class="skeleton" style="width:60%;height:16px"></span></div>';
      try {
        const data = await fetchList();
        state.lastRows = data.list;
        box.innerHTML = renderTable(data.list) + renderPagination(data.total);
      } catch (e) {
        box.innerHTML = `<div class="empty"><p>加载失败：${esc(e.message)}</p></div>`;
      }
    }

    async function render(container) {
      container.innerHTML = `
        <div class="page-header">
          <div><h2>${cfg.title}</h2><div class="desc">${cfg.desc}</div></div>
        </div>
        <div class="card card-pad" id="${cfg.mountId}">
          <div class="table-toolbar">
            <div class="search-box">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>
              <input class="form-control" id="${cfg.mountId}-kw" placeholder="${cfg.searchPlaceholder || '搜索…'}">
            </div>
            <button class="btn btn-ghost btn-sm" id="${cfg.mountId}-search">查询</button>
            <div class="spacer"></div>
            <button class="btn btn-primary" id="${cfg.mountId}-add">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4"><path d="M12 5v14M5 12h14"/></svg>
              新增${cfg.entityName}
            </button>
          </div>
          <div id="${cfg.mountId}-table"></div>
        </div>`;

      await loadOptions();
      await refresh();

      const kw = document.getElementById(cfg.mountId + '-kw');
      const doSearch = () => { state.keyword = kw.value.trim(); state.page = 1; refresh(); };
      document.getElementById(cfg.mountId + '-search').addEventListener('click', doSearch);
      kw.addEventListener('keydown', e => { if (e.key === 'Enter') doSearch(); });
      document.getElementById(cfg.mountId + '-add').addEventListener('click', () => openModal(null));

      document.getElementById(cfg.mountId + '-table').addEventListener('click', async e => {
        const pg = e.target.closest('[data-pg]');
        if (pg) {
          const v = pg.dataset.pg;
          if (v === 'prev') state.page--; else if (v === 'next') state.page++; else state.page = +v;
          refresh();
          return;
        }
        const btn = e.target.closest('[data-act]');
        if (!btn) return;
        const id = +btn.dataset.id;
        const row = (state.lastRows || []).find(r => r.id === id);
        if (!row) { API.toast('数据已变化，请刷新后重试', 'info'); refresh(); return; }
        if (btn.dataset.act === 'edit') openModal(row);
        if (btn.dataset.act === 'del') openDelete(row);
      });
    }

    return { render };
  }

  /* ---------------- 四个实体页配置 ---------------- */
  const genderBadge = g => g === '男'
    ? '<span class="badge badge-info">' + esc(g) + '</span>'
    : '<span class="badge badge-brand">' + esc(g) + '</span>';

  const courseStatusBadge = s => s === 'OPEN'
    ? '<span class="badge badge-success"><span class="dot"></span>开设中</span>'
    : '<span class="badge badge-gray">已停开</span>';

  window.Pages = window.Pages || {};
  window.Pages.students = createCrudPage({
    api: '/students', entityName: '学生', title: '学生管理',
    desc: '在校学生档案的增删改查，支持按姓名 / 学号 / 专业模糊搜索', mountId: 'pg-students',
    searchPlaceholder: '搜索姓名 / 学号 / 专业…', nameField: 'name',
    columns: [
      { key: 'studentNo', label: '学号' },
      { key: 'name', label: '姓名' },
      { key: 'gender', label: '性别', render: r => genderBadge(r.gender) },
      { key: 'className', label: '班级' },
      { key: 'major', label: '专业' },
      { key: 'grade', label: '年级' },
      { key: 'phone', label: '联系电话' },
    ],
    fields: [
      { name: 'studentNo', label: '学号', required: true, placeholder: '如 S2024013' },
      { name: 'name', label: '姓名', required: true },
      { name: 'gender', label: '性别', type: 'select', required: true, options: [{ value: '男', label: '男' }, { value: '女', label: '女' }] },
      { name: 'classId', label: '所属班级', type: 'select', required: true, optionsApi: '/classes' },
      { name: 'major', label: '专业', required: true },
      { name: 'grade', label: '年级', required: true, placeholder: '如 2024' },
      { name: 'phone', label: '联系电话', span2: true },
    ],
  });

  window.Pages.teachers = createCrudPage({
    api: '/teachers', entityName: '教师', title: '教师管理',
    desc: '任课教师档案维护，职称与所属学院可筛选', mountId: 'pg-teachers',
    searchPlaceholder: '搜索姓名 / 工号 / 学院…', nameField: 'name',
    columns: [
      { key: 'teacherNo', label: '工号' },
      { key: 'name', label: '姓名' },
      { key: 'title', label: '职称' },
      { key: 'department', label: '所属学院' },
    ],
    fields: [
      { name: 'teacherNo', label: '工号', required: true, placeholder: '如 T009' },
      { name: 'name', label: '姓名', required: true },
      { name: 'title', label: '职称', type: 'select', required: true, options: ['教授', '副教授', '讲师', '助教'].map(x => ({ value: x, label: x })) },
      { name: 'department', label: '所属学院', required: true },
    ],
  });

  window.Pages.courses = createCrudPage({
    api: '/courses', entityName: '课程', title: '课程管理',
    desc: '开课信息维护：学分、容量、任课教师与开设状态', mountId: 'pg-courses',
    searchPlaceholder: '搜索课程名 / 课程代码…', nameField: 'name',
    columns: [
      { key: 'courseCode', label: '课程代码' },
      { key: 'name', label: '课程名称' },
      { key: 'category', label: '课程分类', render: r => {
        const map = { '通识必修': 'badge-brand', '学科基础': 'badge-info', '专业核心': 'badge-success', '专业选修': 'badge-warning', '实践环节': 'badge-danger' };
        return `<span class="badge ${map[r.category] || 'badge-gray'}">${r.category || '未分类'}</span>`;
      } },
      { key: 'teacherName', label: '任课教师' },
      { key: 'credits', label: '学分' },
      { key: 'hours', label: '课时' },
      { key: 'capacity', label: '容量' },
      { key: 'enrolled', label: '已选' },
      { key: 'status', label: '状态', render: r => courseStatusBadge(r.status) },
    ],
    fields: [
      { name: 'courseCode', label: '课程代码', required: true, placeholder: '如 CS107' },
      { name: 'name', label: '课程名称', required: true },
      { name: 'teacherId', label: '任课教师', type: 'select', required: true, optionsApi: '/teachers' },
      { name: 'credits', label: '学分', type: 'number', required: true, step: '0.5' },
      { name: 'hours', label: '课时', type: 'number', required: true },
      { name: 'capacity', label: '容量', type: 'number', required: true },
      { name: 'category', label: '课程分类', type: 'select', required: true, default: '专业选修',
        options: ['通识必修', '学科基础', '专业核心', '专业选修', '实践环节'].map(x => ({ value: x, label: x })) },
      { name: 'semester', label: '开课学期', type: 'select', required: true, default: '2026-2027-1',
        options: [{ value: '2026-2027-1', label: '2026-2027 第一学期' }, { value: '2026-2027-2', label: '2026-2027 第二学期' }] },
      { name: 'status', label: '开设状态', type: 'select', required: true, default: 'OPEN',
        options: [{ value: 'OPEN', label: '开设中' }, { value: 'CLOSED', label: '已停开' }] },
    ],
  });

  window.Pages.classes = createCrudPage({
    api: '/classes', entityName: '班级', title: '班级管理',
    desc: '班级信息维护与班主任指派（班级下有学生时不可删除）', mountId: 'pg-classes',
    searchPlaceholder: '搜索班级名 / 专业…', nameField: 'className',
    columns: [
      { key: 'className', label: '班级名称' },
      { key: 'major', label: '专业' },
      { key: 'grade', label: '年级' },
      { key: 'headTeacherName', label: '班主任' },
    ],
    fields: [
      { name: 'className', label: '班级名称', required: true, placeholder: '如 计算机 2024-3 班', span2: true },
      { name: 'major', label: '专业', required: true },
      { name: 'grade', label: '年级', required: true, placeholder: '如 2024' },
      { name: 'headTeacherId', label: '班主任', type: 'select', required: true, optionsApi: '/teachers' },
    ],
  });
})();
