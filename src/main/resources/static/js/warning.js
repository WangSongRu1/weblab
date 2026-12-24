/**
 * warning.js — 学业预警 [F 维护]
 * 预警名单（不及格 ≥ 2 门或 GPA < 2.0）+ 等级分布图。
 * 数据来自 /api/students/warnings（B2 计算，规则见分工策略）。
 */
(function () {
  'use strict';
  const esc = s => String(s === null || s === undefined ? '' : s)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

  let chart = null;

  async function render(container) {
    if (chart) { try { chart.dispose(); } catch (e) {} chart = null; }

    container.innerHTML = `
      <div class="page-header">
        <div><h2>学业预警</h2><div class="desc">预警规则：不及格课程 ≥ 2 门，或 GPA 低于 2.0（数据由后端按学期计算）</div></div>
      </div>
      <div class="stat-grid" id="warnStats" style="grid-template-columns:repeat(auto-fit,minmax(170px,1fr))">
        ${[1, 2, 3].map(() => '<div class="card stat-card"><div class="skeleton" style="width:100%;height:44px"></div></div>').join('')}
      </div>
      <div class="chart-grid">
        <div class="card card-pad">
          <div class="card-title">预警学生名单</div>
          <div id="warnTable"></div>
        </div>
        <div class="card card-pad">
          <div class="card-title">预警等级分布</div>
          <div class="chart-box" id="warnChart"></div>
        </div>
      </div>`;

    let list;
    try {
      list = await API.get('/students/warnings');
    } catch (e) {
      container.querySelector('#warnTable').innerHTML = `<div class="empty"><p>加载失败：${esc(e.message)}</p></div>`;
      return;
    }

    const high = list.filter(w => w.level === 'HIGH').length;
    const mid = list.filter(w => w.level === 'MEDIUM').length;
    const icons = {
      total: '<svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 3 2 20h20L12 3Z"/><path d="M12 10v4M12 17.5v.5"/></svg>',
      high: '<svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M12 7v6M12 16.5v.5"/></svg>',
      mid: '<svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 9v4M12 17h.01"/><path d="M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0Z"/></svg>',
    };
    container.querySelector('#warnStats').innerHTML = `
      <div class="card stat-card"><div class="ic c5">${icons.total}</div><div><div class="num">${list.length}</div><div class="lbl">预警学生总数</div></div></div>
      <div class="card stat-card"><div class="ic c4">${icons.high}</div><div><div class="num">${high}</div><div class="lbl">高风险（不及格≥2）</div></div></div>
      <div class="card stat-card"><div class="ic c3">${icons.mid}</div><div><div class="num">${mid}</div><div class="lbl">中风险（GPA&lt;2.0）</div></div></div>`;

    const box = container.querySelector('#warnTable');
    if (!list.length) {
      box.innerHTML = '<div class="empty"><p>本学期暂无预警学生，运行良好</p></div>';
    } else {
      box.innerHTML = `<div class="table-wrap"><table class="data-table">
        <thead><tr><th>学生</th><th>班级</th><th>GPA</th><th>不及格</th><th>预警原因</th><th>等级</th></tr></thead>
        <tbody>${list.map(w => `
          <tr>
            <td><b>${esc(w.name)}</b><div style="font-size:11.5px;color:var(--text-3)">${esc(w.studentNo)}</div></td>
            <td>${esc(w.className)}</td>
            <td><span class="gpa-pill ${w.gpa < 2.0 ? 'bad' : ''}">${w.gpa}</span></td>
            <td>${w.failCount} 门${w.failCourses.length ? `<div style="font-size:11.5px;color:var(--text-3)">${esc(w.failCourses.join('、'))}</div>` : ''}</td>
            <td style="font-size:12.5px;max-width:260px">${esc(w.reason)}</td>
            <td>${w.level === 'HIGH'
              ? '<span class="warn-level HIGH"><span class="dot"></span>高风险</span>'
              : '<span class="warn-level MEDIUM"><span class="dot"></span>中风险</span>'}</td>
          </tr>`).join('')}
        </tbody></table></div>`;
    }

    if (window.echarts && list.length) {
      chart = echarts.init(container.querySelector('#warnChart'));
      chart.setOption({
        tooltip: { trigger: 'item' },
        legend: { bottom: 0, textStyle: { color: '#6b7280', fontSize: 12 } },
        series: [{
          type: 'pie', radius: ['42%', '68%'], center: ['50%', '44%'],
          itemStyle: { borderRadius: 8, borderColor: '#fff', borderWidth: 3 },
          label: { show: true, formatter: '{b}\n{c} 人', fontSize: 12, color: '#374151' },
          data: [
            { value: high, name: '高风险', itemStyle: { color: '#ef4444' } },
            { value: mid, name: '中风险', itemStyle: { color: '#f59e0b' } },
          ],
        }],
      });
    }
  }

  window.Pages = window.Pages || {};
  window.Pages.warning = { render };
})();
