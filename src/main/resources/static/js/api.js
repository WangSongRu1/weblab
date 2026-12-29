/**
 * api.js — 统一请求封装（F 岗公共件）
 *
 * 职责：
 *   1. 统一注入 JWT Token（Authorization: Bearer <token>）
 *   2. 统一处理错误码：401 跳登录页；400/403/409/500 Toast 提示业务信息
 *   3. USE_MOCK 开关：契约冻结后后端就绪前走本地 MockDB；接口就绪改 false 即切真接口
 *   4. 统一返回体约定 { code, message, data }
 *
 * 用法：
 *   API.get('/students', { params: { page: 1, size: 10, keyword: '李' } })
 *   API.post('/enrollments', { studentId: 1, courseId: 2 })
 *   API.put('/enrollments/12/score', { score: 91 })
 *   API.del('/students/3')
 */
(function () {
  'use strict';

  const TOKEN_KEY = 'eduadmin_token';
  const USER_KEY = 'eduadmin_user';

  const config = {
    BASE_URL: '',        // 同源部署时为空；联调后端分离部署时填 'http://localhost:8080'
    USE_MOCK: false,     // 真实 B/S 模式；纯静态演示时可临时改为 true
  };

  /* ---------------- Token 存取 ---------------- */
  function getToken() { return localStorage.getItem(TOKEN_KEY); }
  function setSession(token, user) {
    localStorage.setItem(TOKEN_KEY, token);
    localStorage.setItem(USER_KEY, JSON.stringify(user || {}));
  }
  function getUser() {
    try { return JSON.parse(localStorage.getItem(USER_KEY)) || null; }
    catch (e) { return null; }
  }
  function clearSession() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  }
  function logout(toastMsg) {
    clearSession();
    if (toastMsg) sessionStorage.setItem('eduadmin_flash', toastMsg);
    window.location.href = 'index.html';
  }

  /* ---------------- Toast ---------------- */
  function toast(message, type) {
    let host = document.querySelector('.toast-host');
    if (!host) {
      host = document.createElement('div');
      host.className = 'toast-host';
      document.body.appendChild(host);
    }
    const el = document.createElement('div');
    el.className = 'toast toast-' + (type || 'info');
    el.textContent = message;
    host.appendChild(el);
    requestAnimationFrame(() => el.classList.add('show'));
    setTimeout(() => {
      el.classList.remove('show');
      setTimeout(() => el.remove(), 300);
    }, 2600);
  }

  /* ---------------- Token 滑动续期 ---------------- */
  // Token 剩余不足 15 分钟时，自动调用 /api/auth/refresh 换取新 Token，避免长时间演示中途掉线
  const REFRESH_AHEAD_MS = 15 * 60 * 1000;
  let refreshing = null;

  function tokenExpireAt(token) {
    try {
      const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
      const json = JSON.parse(atob(payload));
      return json.exp ? json.exp * 1000 : 0;
    } catch (e) { return 0; }
  }

  function refreshIfNeeded() {
    const token = getToken();
    if (!token) return Promise.resolve();
    const exp = tokenExpireAt(token);
    if (!exp || exp - Date.now() > REFRESH_AHEAD_MS) return Promise.resolve();
    if (refreshing) return refreshing;
    refreshing = fetch(config.BASE_URL + '/api/auth/refresh', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + token },
    })
      .then(r => r.json())
      .then(json => { if (json.code === 200 && json.data && json.data.token) setSession(json.data.token, getUser() || {}); })
      .catch(() => {})
      .then(() => { refreshing = null; });
    return refreshing;
  }

  /* ---------------- 请求 ---------------- */
  function buildQuery(params) {
    if (!params) return '';
    const qs = Object.entries(params)
      .filter(([, v]) => v !== undefined && v !== null && v !== '')
      .map(([k, v]) => encodeURIComponent(k) + '=' + encodeURIComponent(v))
      .join('&');
    return qs ? '?' + qs : '';
  }

  async function request(method, path, { params, body } = {}) {
    if (config.USE_MOCK) {
      const res = await window.MockDB.handle(method, path, {
        params: params || {},
        body: body || null,
        ctx: { userId: (getUser() || {}).userId },
      });
      return handleResult(method, path, res);
    }

    if (!/^\/auth\/(login|refresh)/.test(path)) await refreshIfNeeded();

    const headers = { 'Content-Type': 'application/json' };
    const token = getToken();
    if (token) headers['Authorization'] = 'Bearer ' + token;

    let res;
    try {
      const apiPath = path.startsWith('/api/') ? path : '/api' + path;
      res = await fetch(config.BASE_URL + apiPath + buildQuery(params), {
        method,
        headers,
        body: body ? JSON.stringify(body) : undefined,
      });
    } catch (err) {
      toast('网络异常，请检查后端服务是否启动', 'error');
      throw err;
    }
    let json;
    try { json = await res.json(); }
    catch (e) { json = { code: res.status, message: '响应格式错误', data: null }; }
    return handleResult(method, path, json);
  }

  function handleResult(method, path, json) {
    if (json.code === 401) { logout('登录已过期，请重新登录'); throw new Error(json.message); }
    if (json.code !== 200) {
      toast(json.message || ('请求失败（' + json.code + '）'), 'error');
      const err = new Error(json.message || '请求失败');
      err.code = json.code;
      err.data = json.data;
      throw err;
    }
    if (method !== 'GET' && json.message && json.message !== 'ok') toast(json.message, 'success');
    return json.data;
  }

  window.API = {
    get: (path, opts) => request('GET', path, opts),
    post: (path, body, opts) => request('POST', path, { ...opts, body }),
    put: (path, body, opts) => request('PUT', path, { ...opts, body }),
    del: (path, opts) => request('DELETE', path, opts),
    getToken, setSession, getUser, clearSession, logout, toast,
  };
})();
