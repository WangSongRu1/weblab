/**
 * dashboard.js — 首页数据看板 [F 维护]
 * 统计卡片 + ECharts 图表（成绩分布柱状图、选课热度 Top10 条形图）。
 * 按角色微调：学生视角优先展示个人学业概览。
 */
(function () {
  'use strict';

  let chartRefs = [];

  function disposeCharts() {
    chartRefs.forEach(c => { try { c.dispose(); } catch (e) {} });
    chartRefs = [];
    window.removeEventListener('resize', onResize);
  }
  function onResize() { chartRefs.forEach(c => { try { c.resize(); } catch (e) {} }); }

  function makeChart(el, option) {
    if (!window.echarts) {
      el.innerHTML = '<div class="empty"><p>ECharts 未加载（检查网络或本地化 echarts.min.js）</p></div>';
      return null;
    }
    const chart = echarts.init(el);
    chart.setOption(option);
    chartRefs.push(chart);
    return chart;
  }

  const ICONS = {
    students: '<svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 10 12 5 2 10l10 5 10-5Z"/><path d="M6 12.5V17c0 1.7 2.7 3 6 3s6-1.3 6-3v-4.5"/></svg>',
    course: '<svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 19V5a2 2 0 0 1 2-2h14v16H6a2 2 0 0 0-2 2Zm0 0a2 2 0 0 0 2 2h14"/><path d="M9 7h7M9 11h5"/></svg>',
    enroll: '<svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/><circle cx="12" cy="12" r="9"/></svg>',
    warn: '<svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 3 2 20h20L12 3Z"/><path d="M12 10v4M12 17.5v.5"/></svg>',
    gpa: '<svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 17l5-6 4 4 6-8 3 4"/><path d="M3 21h18"/></svg>',
    credit: '<svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 3"/></svg>',
  };

  function statCard(iconCls, icon, num, lbl, trend) {
    return `
      <div class="card stat-card">
        <div class="ic ${iconCls}">${icon}</div>
        <div><div class="num">${num}</div><div class="lbl">${lbl}</div></div>
        ${trend ? `<span class="fx-trend">${trend}</span>` : ''}
      </div>`;
  }

  async function render(container, user) {
    disposeCharts();
    container.innerHTML = `
      <div class="page-header">
        <div><h2>数据看板</h2><div class="desc">教务运行核心指标实时一览 · 2026-2027 第一学期</div></div>
      </div>
      <div class="stat-grid" id="statGrid">
        ${[1, 2, 3, 4].map(() => '<div class="card stat-card"><div class="skeleton" style="width:100%;height:44px"></div></div>').join('')}
      </div>
      <div class="chart-grid">
        <div class="card card-pad">
          <div class="card-title">成绩分布</div>
          <div class="chart-box" id="chartScore"></div>
        </div>
        <div class="card card-pad">
          <div class="card-title">选课热度 Top10</div>
          <div class="chart-box" id="chartHot"></div>
        </div>
      </div>`;
    window.addEventListener('resize', onResize);

    const [overview, dist, hot] = await Promise.all([
      API.get('/stats/overview'),
      API.get('/stats/score-distribution'),
      API.get('/stats/course-popularity'),
    ]);

    let cards = '';
    if (user.role === 'STUDENT') {
      let profile = null;
      try { profile = await API.get('/innovation/profile', { params: { studentId: user.refId } }); } catch (e) {}
      cards =
        statCard('c1', ICONS.gpa, profile ? profile.gpa : '-', '我的 GPA') +
        statCard('c2', ICONS.enroll, overview.enrollmentCount, '全校选课人次') +
        statCard('c3', ICONS.credit, profile ? profile.doneCredits + ' / ' + profile.requiredCredits : '-', '已获学分 / 要求学分') +
        statCard(overview.warningCount ? 'c5' : 'c4', ICONS.warn, overview.warningCount, '预警学生（全校）');
    } else {
      cards =
        statCard('c1', ICONS.students, overview.studentCount, '在校学生', '6 个班级') +
        statCard('c2', ICONS.course, overview.courseCount, '开设课程', '本学期') +
        statCard('c3', ICONS.enroll, overview.enrollmentCount, '选课人次', '实时统计') +
        statCard(overview.warningCount ? 'c5' : 'c4', ICONS.warn, overview.warningCount, '学业预警', '需关注');
    }
    if (user.role !== 'STUDENT') {
      cards += statCard('c2', ICONS.gpa, overview.avgGpa, '全校平均 GPA');
    }
    document.getElementById('statGrid').innerHTML = cards;

    makeChart(document.getElementById('chartScore'), {
      tooltip: { trigger: 'axis' },
      grid: { left: 40, right: 20, top: 30, bottom: 30 },
      xAxis: { type: 'category', data: dist.map(d => d.label), axisLine: { lineStyle: { color: '#cbd5e1' } } },
      yAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#f1f5f9' } } },
      series: [{
        type: 'bar', data: dist.map(d => d.count), barWidth: '46%',
        itemStyle: {
          borderRadius: [8, 8, 0, 0],
          color: { type: 'linear', x: 0, y: 0, x2: 0, y2: 1, colorStops: [
            { offset: 0, color: '#6366f1' }, { offset: 1, color: '#a5b4fc' }] },
        },
        label: { show: true, position: 'top', color: '#6b7280', fontSize: 12 },
      }],
    });

    const hotData = hot.slice().reverse();
    makeChart(document.getElementById('chartHot'), {
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      grid: { left: 8, right: 34, top: 10, bottom: 10, containLabel: true },
      xAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#f1f5f9' } } },
      yAxis: { type: 'category', data: hotData.map(d => d.name), axisLine: { show: false }, axisTick: { show: false } },
      series: [{
        type: 'bar', data: hotData.map(d => d.count), barWidth: '55%',
        itemStyle: {
          borderRadius: [0, 8, 8, 0],
          color: { type: 'linear', x: 0, y: 0, x2: 1, y2: 0, colorStops: [
            { offset: 0, color: '#38bdf8' }, { offset: 1, color: '#6366f1' }] },
        },
        label: { show: true, position: 'right', color: '#6b7280', fontSize: 11 },
      }],
    });
  }

  window.Pages = window.Pages || {};
  window.Pages.dashboard = { render, destroy: disposeCharts };
})();
