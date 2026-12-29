/**
 * effects.js — 全局可插拔动效引擎（EduAdmin 选课系统）
 *
 * 引入 css/style.css（已含动效样式）+ js/effects.js 后自动生效：
 *   1. 页面切换 / 列表渲染：错峰入场动画
 *   2. 单条新增（选课卡片、表格行、课程块）：插入动画 + 高亮光环
 *   3. 按钮点击：涟漪反馈
 *   4. 数字指标：滚动计数
 *   5. Toast：图标、进度条与「撤销」等动作按钮
 *
 * 业务代码可主动调用：
 *   FX.insert(el)            为新增元素播放插入动画
 *   FX.remove(el, callback)  为移除元素播放退场动画后回调
 *   FX.countUp(el)           数字滚动
 */
(function () {
  'use strict';

  const SELECTOR = '.page-header, .card, .stat-card, .course-card, .course-block, .data-table tbody tr, .mini, .schedule-summary .mini';
  let initialized = false;
  let enterTimer = null;

  function reduced() {
    return window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  }

  function stagger(elements, cls, step) {
    if (reduced()) return;
    const list = Array.from(elements).slice(0, 40);
    list.forEach((el, i) => {
      if (el.dataset.fxAnimated === '1') return;
      el.dataset.fxAnimated = '1';
      el.style.setProperty('--fx-delay', Math.min(i * (step || 35), 320) + 'ms');
      el.classList.add(cls);
    });
  }

  /** 为容器内的模块播放错峰入场动画 */
  function enter(root) {
    if (!root || reduced()) return;
    const targets = root.querySelectorAll(SELECTOR);
    stagger(targets, 'fx-enter', 30);
  }

  /** 为单个新插入元素播放插入动画 */
  function insert(el, variant) {
    if (!el || reduced()) return;
    el.dataset.fxAnimated = '1';
    const cls = variant || (el.classList.contains('course-block') ? 'fx-insert-block' : 'fx-insert');
    el.classList.add(cls);
    const clear = () => el.classList.remove(cls);
    el.addEventListener('animationend', clear, { once: true });
    setTimeout(clear, 1000);
  }

  /** 退场动画完成后执行回调（用于退选、删除等实时刷新） */
  function remove(el, done) {
    if (!el || reduced()) { if (done) done(); return; }
    el.classList.add('fx-remove');
    setTimeout(() => { if (done) done(); }, 280);
  }

  /** 数字滚动动画，保留原文本中的小数位与后缀 */
  function countUp(el) {
    if (!el || reduced()) return;
    const raw = (el.textContent || '').trim();
    const m = raw.match(/^([+-]?\d+(?:\.\d+)?)(.*)$/);
    if (!m) return;
    const target = parseFloat(m[1]);
    const suffix = m[2] || '';
    const decimals = (m[1].split('.')[1] || '').length;
    const start = performance.now();
    const duration = 620;
    function tick(now) {
      const p = Math.min(1, (now - start) / duration);
      const eased = 1 - Math.pow(1 - p, 3);
      el.textContent = (target * eased).toFixed(decimals) + suffix;
      if (p < 1) requestAnimationFrame(tick);
      else el.textContent = raw;
    }
    requestAnimationFrame(tick);
  }

  /** 按钮涟漪 */
  function ripple(e) {
    const btn = e.target.closest('.btn');
    if (!btn || btn.disabled || reduced()) return;
    const r = btn.getBoundingClientRect();
    const span = document.createElement('span');
    span.className = 'btn-ripple';
    span.style.left = (e.clientX - r.left - 45) + 'px';
    span.style.top = (e.clientY - r.top - 45) + 'px';
    btn.appendChild(span);
    setTimeout(() => span.remove(), 580);
  }

  /** 监听 DOM 新增，自动应用入场 / 插入动画 */
  function observe() {
    const host = document.getElementById('pageContainer') || document.body;
    const observer = new MutationObserver(mutations => {
      const added = [];
      for (const m of mutations) {
        for (const node of m.addedNodes) {
          if (node.nodeType !== 1) continue;
          if (node.matches && node.matches(SELECTOR)) added.push(node);
          if (node.querySelectorAll) {
            node.querySelectorAll(SELECTOR).forEach(el => added.push(el));
          }
        }
      }
      if (!added.length) return;
      const unique = [...new Set(added)].filter(el => el.dataset.fxAnimated !== '1');
      if (!unique.length) return;

      // 大批量渲染视为页面/列表入场；单条新增视为插入动画
      const bulk = unique.length >= 3 || unique.some(el => el.classList.contains('page-header'));
      if (bulk) {
        unique.forEach(el => {
          if (el.classList.contains('course-block')) {
            el.dataset.fxAnimated = '1';
            const idx = Array.from(el.parentNode.querySelectorAll('.course-block')).indexOf(el);
            el.style.setProperty('--fx-delay', Math.min(idx * 40, 280) + 'ms');
            el.classList.add('fx-insert-block');
          }
        });
        const others = unique.filter(el => !el.classList.contains('course-block'));
        stagger(others, 'fx-enter', 28);
        clearTimeout(enterTimer);
        enterTimer = setTimeout(() => {
          document.querySelectorAll('.stat-card .num').forEach(countUp);
        }, 120);
      } else {
        unique.forEach(el => insert(el));
      }
    });
    observer.observe(host, { childList: true, subtree: true });
  }

  /** 增强 API.toast：图标 + 进度条 + 可选动作按钮 */
  function enhanceToast() {
    if (!window.API || window.API._fxToast) return;
    const original = window.API.toast;
    const icons = { success: '✓', error: '!', info: 'i' };
    window.API.toast = function (message, type, action) {
      let host = document.querySelector('.toast-host');
      if (!host) {
        host = document.createElement('div');
        host.className = 'toast-host';
        document.body.appendChild(host);
      }
      const el = document.createElement('div');
      el.className = 'toast toast-' + (type || 'info');
      const ico = document.createElement('span');
      ico.className = 'toast-ico';
      ico.textContent = icons[type || 'info'] || 'i';
      const txt = document.createElement('span');
      txt.textContent = message;
      el.appendChild(ico);
      el.appendChild(txt);
      if (action && action.label && typeof action.onClick === 'function') {
        const btn = document.createElement('button');
        btn.className = 'toast-action';
        btn.type = 'button';
        btn.textContent = action.label;
        btn.addEventListener('click', () => {
          el.remove();
          action.onClick();
        });
        el.appendChild(btn);
      }
      const bar = document.createElement('span');
      bar.className = 'toast-bar';
      el.appendChild(bar);
      host.appendChild(el);
      setTimeout(() => {
        el.style.opacity = '0';
        el.style.transform = 'translateY(-12px)';
        setTimeout(() => el.remove(), 260);
      }, action ? 5000 : 2600);
      return el;
    };
    window.API._fxToast = true;
  }

  function init() {
    if (initialized) return;
    initialized = true;
    document.addEventListener('click', ripple);
    enhanceToast();
    observe();
    enter(document.getElementById('pageContainer') || document.body);
  }

  window.FX = { init, enter, insert, remove, countUp };
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init);
  else init();
})();
