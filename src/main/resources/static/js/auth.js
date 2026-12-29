/**
 * auth.js — 登录、角色权限与菜单 [F 维护]
 *
 * 两部分：
 *   1. index.html 登录逻辑（检测 #loginForm 存在即初始化）
 *   2. main.html 页面守卫 + 角色菜单 + hash 路由调度
 *
 * 页面注册：各功能模块（dashboard.js / baseData.js / ...）向
 * window.Pages 注册渲染函数，Auth 按角色过滤菜单并调度。
 */
(function () {
  'use strict';

  /* ---------------- 菜单与页面注册表 ---------------- */
  const ICONS = {
    dashboard: '<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="9" rx="1.5"/><rect x="14" y="3" width="7" height="5" rx="1.5"/><rect x="14" y="12" width="7" height="9" rx="1.5"/><rect x="3" y="16" width="7" height="5" rx="1.5"/></svg>',
    students: '<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 10 12 5 2 10l10 5 10-5Z"/><path d="M6 12.5V17c0 1.7 2.7 3 6 3s6-1.3 6-3v-4.5"/></svg>',
    teachers: '<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="8" r="4"/><path d="M4 21c0-4 3.6-6.5 8-6.5s8 2.5 8 6.5"/></svg>',
    courses: '<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 19V5a2 2 0 0 1 2-2h14v16H6a2 2 0 0 0-2 2Zm0 0a2 2 0 0 0 2 2h14"/><path d="M9 7h7M9 11h5"/></svg>',
    classes: '<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18M5 21V8l7-5 7 5v13"/><path d="M9 21v-6h6v6"/></svg>',
    enrollment: '<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/><circle cx="12" cy="12" r="9"/></svg>',
    schedule: '<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="17" rx="2"/><path d="M3 9h18M8 2v4M16 2v4M8 13h3M8 17h6"/></svg>',
    warning: '<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 3 2 20h20L12 3Z"/><path d="M12 10v4M12 17.5v.5"/></svg>',
    innovation: '<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2a7 7 0 0 0-4 12.7V17a1 1 0 0 0 1 1h6a1 1 0 0 0 1-1v-2.3A7 7 0 0 0 12 2Z"/><path d="M9 21h6"/></svg>',
  };

  /* roles: 空数组 = 全部角色可见 */
  const MENU = [
    { group: '总览', items: [
      { hash: 'dashboard', title: '数据看板', icon: 'dashboard' },
    ]},
    { group: '基础数据', roles: ['ADMIN'], items: [
      { hash: 'students', title: '学生管理', icon: 'students', roles: ['ADMIN'] },
      { hash: 'teachers', title: '教师管理', icon: 'teachers', roles: ['ADMIN'] },
      { hash: 'courses', title: '课程管理', icon: 'courses', roles: ['ADMIN'] },
      { hash: 'classes', title: '班级管理', icon: 'classes', roles: ['ADMIN'] },
    ]},
    { group: '教学运行', items: [
      { hash: 'enrollment', title: '选课与成绩', icon: 'enrollment' },
      { hash: 'schedule', title: '课表与排课', icon: 'schedule' },
      { hash: 'warning', title: '学业预警', icon: 'warning', roles: ['ADMIN', 'TEACHER'] },
    ]},
    { group: '智能创新', items: [
      { hash: 'innovation', title: '智能助手', icon: 'innovation', roles: ['STUDENT', 'ADMIN'] },
    ]},
  ];

  const PAGE_TITLES = {
    dashboard: '数据看板', students: '学生管理', teachers: '教师管理', courses: '课程管理',
    classes: '班级管理', enrollment: '选课与成绩', schedule: '课表与排课',
    warning: '学业预警', innovation: '智能助手',
  };

  /* ---------------- 登录页逻辑 ---------------- */
  const demoAccounts = {
    STUDENT: { username: 'student01', password: '123456', label: 'student01' },
    TEACHER: { username: 'teacher01', password: '123456', label: 'teacher01' },
    ADMIN: { username: 'admin', password: 'admin123', label: 'admin' },
  };

  function initLoginPage() {
    const form = document.getElementById('loginForm');
    if (!form) return;
    const tabs = document.getElementById('loginTabs');
    const uInput = document.getElementById('username');
    const pInput = document.getElementById('password');
    const hintUser = document.getElementById('hintUser');
    const hintPass = document.getElementById('hintPass');
    const btn = document.getElementById('loginBtn');

    let role = 'STUDENT';
    const flash = sessionStorage.getItem('eduadmin_flash');
    if (flash) { API.toast(flash, 'info'); sessionStorage.removeItem('eduadmin_flash'); }

    tabs.addEventListener('click', e => {
      const b = e.target.closest('button[data-role]');
      if (!b) return;
      tabs.querySelectorAll('button').forEach(x => x.classList.remove('active'));
      b.classList.add('active');
      role = b.dataset.role;
      const acc = demoAccounts[role];
      uInput.value = acc.username;
      pInput.value = acc.password;
      hintUser.textContent = acc.label;
      hintPass.textContent = acc.password;
    });
    uInput.value = demoAccounts.STUDENT.username;
    pInput.value = demoAccounts.STUDENT.password;

    form.addEventListener('submit', async e => {
      e.preventDefault();
      btn.disabled = true;
      btn.innerHTML = '<span class="spinner"></span> 登录中…';
      try {
        const data = await API.post('/auth/login', {
          username: uInput.value.trim(), password: pInput.value,
        });
        API.setSession(data.token, {
          userId: data.userId, refId: data.refId, role: data.role, realName: data.realName,
          username: uInput.value.trim(),
        });
        location.href = 'main.html#dashboard';
      } catch (err) {
        btn.disabled = false;
        btn.textContent = '登 录';
      }
    });
  }

  /* ---------------- main.html 框架逻辑 ---------------- */
  function visibleMenu(user) {
    return MENU.map(g => {
      const items = g.items.filter(it => !it.roles || it.roles.includes(user.role));
      return { ...g, items };
    }).filter(g => g.items.length);
  }

  function renderSidebar(user) {
    const host = document.getElementById('menu');
    host.innerHTML = visibleMenu(user).map(g => `
      <div class="menu-caption">${g.group}</div>
      ${g.items.map(it => `
        <div class="menu-item" data-hash="${it.hash}">
          ${ICONS[it.icon]}<span>${it.title}</span>
        </div>`).join('')}
    `).join('');
    host.addEventListener('click', e => {
      const item = e.target.closest('.menu-item');
      if (item) location.hash = item.dataset.hash;
    });
  }

  function renderTopbar(user) {
    document.getElementById('topbarTitle').textContent = '数据看板';
    document.getElementById('crumbRole').textContent =
      user.role === 'ADMIN' ? '管理员' : user.role === 'TEACHER' ? '教师' : '学生';
    const chip = document.getElementById('userChip');
    chip.querySelector('.u-name').textContent = user.realName || user.username;
    chip.querySelector('.u-role').textContent =
      user.role === 'ADMIN' ? '系统管理员' : user.role === 'TEACHER' ? '任课教师' : '在校学生';
    const initial = (user.realName || user.username || '·').slice(0, 1);
    chip.querySelector('.avatar').textContent = initial;
    document.getElementById('logoutBtn').addEventListener('click', () => API.logout());
    const pwdBtn = document.getElementById('pwdBtn');
    if (pwdBtn) pwdBtn.addEventListener('click', openPasswordModal);
  }

  /* 修改密码弹窗：前端先做一次强度校验，后端会再次校验原密码与复杂度 */
  function openPasswordModal() {
    const mask = document.createElement('div');
    mask.className = 'modal-mask';
    mask.innerHTML = `
      <div class="modal" style="max-width:420px">
        <div class="modal-head"><h3>修改密码</h3><button class="modal-close" data-close>✕</button></div>
        <div class="modal-body"><form id="pwdForm" autocomplete="off"><div class="form-grid">
          <div class="form-item span-2"><label><span class="req">*</span>当前密码</label>
            <input type="password" class="form-control" name="oldPassword" required autocomplete="current-password"></div>
          <div class="form-item span-2"><label><span class="req">*</span>新密码</label>
            <input type="password" class="form-control" name="newPassword" required minlength="8" placeholder="至少 8 位，同时包含字母和数字" autocomplete="new-password"></div>
          <div class="form-item span-2"><label><span class="req">*</span>确认新密码</label>
            <input type="password" class="form-control" name="confirmPassword" required autocomplete="new-password"></div>
        </div></form></div>
        <div class="modal-foot">
          <button class="btn btn-ghost" data-close>取消</button>
          <button class="btn btn-primary" id="pwdSave">确认修改</button>
        </div>
      </div>`;
    document.body.appendChild(mask);
    const close = () => mask.remove();
    mask.addEventListener('click', e => {
      if (e.target === mask || e.target.closest('[data-close]')) close();
    });
    mask.querySelector('#pwdSave').addEventListener('click', async () => {
      const form = mask.querySelector('#pwdForm');
      const oldPassword = form.oldPassword.value.trim();
      const newPassword = form.newPassword.value;
      const confirmPassword = form.confirmPassword.value;
      if (!/^(?=.*[A-Za-z])(?=.*\d).{8,64}$/.test(newPassword)) {
        API.toast('新密码至少 8 位，且同时包含字母和数字', 'error');
        return;
      }
      if (newPassword !== confirmPassword) {
        API.toast('两次输入的新密码不一致', 'error');
        return;
      }
      try {
        await API.post('/auth/password', { oldPassword, newPassword });
        close();
      } catch (e) { /* 错误已由 API 层 Toast 提示 */ }
    });
  }

  function route() {
    const user = API.getUser();
    let hash = (location.hash || '#dashboard').slice(1);
    const menu = visibleMenu(user);
    const allowed = menu.flatMap(g => g.items).map(it => it.hash);
    if (!allowed.includes(hash)) hash = allowed[0];

    document.querySelectorAll('.menu-item').forEach(el =>
      el.classList.toggle('active', el.dataset.hash === hash));
    document.getElementById('topbarTitle').textContent = PAGE_TITLES[hash] || '';
    document.getElementById('crumbPage').textContent = PAGE_TITLES[hash] || '';

    const container = document.getElementById('pageContainer');
    container.innerHTML = '';
    const page = document.createElement('div');
    page.className = 'page';
    container.appendChild(page);

    if (hash === 'innovation') {
      /* 创新页由 I 维护（innovation.html / innovation.js），iframe 集成，F 只管入口与样式 */
      const frame = document.createElement('iframe');
      frame.src = 'innovation.html';
      frame.style.cssText = 'width:100%;height:calc(100vh - var(--topbar-h) - 44px);border:0;border-radius:var(--radius);background:transparent;';
      page.appendChild(frame);
      return;
    }

    const mod = window.Pages && window.Pages[hash];
    if (mod && typeof mod.render === 'function') {
      Promise.resolve(mod.render(page, user)).catch(err => {
        console.error(err);
        page.innerHTML = `<div class="card"><div class="empty"><p>页面加载失败：${(err && err.message) || err}</p></div></div>`;
      });
    } else {
      page.innerHTML = `<div class="card"><div class="empty"><p>模块未注册：Pages.${hash}</p></div></div>`;
    }
  }

  function initMainPage() {
    const user = API.getUser();
    if (!user || !API.getToken()) { location.href = 'index.html'; return; }
    renderSidebar(user);
    renderTopbar(user);
    window.addEventListener('hashchange', route);
    route();

    const toggle = document.getElementById('menuToggle');
    if (toggle) toggle.addEventListener('click', () =>
      document.getElementById('sidebar').classList.toggle('open'));
  }

  window.Auth = { initLoginPage, initMainPage, PAGE_TITLES };
  window.Pages = window.Pages || {};

  document.addEventListener('DOMContentLoaded', () => {
    if (document.getElementById('loginForm')) initLoginPage();
    if (document.getElementById('mainLayout')) initMainPage();
  });
})();
