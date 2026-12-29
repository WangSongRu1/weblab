/**
 * innovation.js — 智能推荐 / 学业画像 / AI 学业助手
 *
 * 文件所有权归 I 岗（《文件结构说明》：innovation.js [I]）；
 * 当前实现为 F 按接口契约提供的可运行基线，I 岗可改写或整体替换，F 负责统一样式与集成。
 *
 * 接口：
 *   GET  /api/innovation/recommend?studentId=   推荐课程 + 匹配分 + 可解释理由
 *   GET  /api/innovation/profile?studentId=     GPA / 学分进度 / 趋势 / 雷达
 *   POST /api/innovation/advice                 { question, studentId } → 文字诊断
 *
 * 降级：后端大模型不可用时 degraded=true，本页标注「离线规则引擎」。
 * 页面可独立打开（自带 mock/api），也可被 main.html 以 iframe 集成。
 */
(function () {
  'use strict';
  const esc = s => String(s === null || s === undefined ? '' : s)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

  const user = API.getUser() || { refId: 1, realName: '同学', role: 'STUDENT' };
  const studentId = user.refId || 1;

  let charts = [];
  function makeChart(el, opt) {
    if (!window.echarts) { el.innerHTML = '<div class="empty"><p>图表组件未加载</p></div>'; return; }
    const c = echarts.init(el);
    c.setOption(opt);
    charts.push(c);
  }
  window.addEventListener('resize', () => charts.forEach(c => { try { c.resize(); } catch (e) {} }));

  /* ---------------- 学业画像 ---------------- */
  async function loadProfile() {
    const pf = await API.get('/innovation/profile', { params: { studentId } });
    document.getElementById('pfGpa').textContent = pf.gpa;

    const CIRC = 2 * Math.PI * 52;
    const pct = Math.min(1, pf.doneCredits / pf.requiredCredits);
    const fg = document.getElementById('creditRingFg');
    fg.style.strokeDashoffset = String(CIRC * (1 - pct));
    document.getElementById('creditRingText').textContent = pf.doneCredits;

    makeChart(document.getElementById('profileCharts'), {
      tooltip: {},
      legend: { bottom: 0, textStyle: { fontSize: 11, color: '#6b7280' } },
      grid: { left: 40, right: 20, top: 30, bottom: 44 },
      xAxis: { type: 'category', gridIndex: 0, data: pf.gpaTrend.map(t => t.semester), axisLabel: { fontSize: 10 } },
      yAxis: { type: 'value', gridIndex: 0, min: 0, max: 4, splitLine: { lineStyle: { color: '#f1f5f9' } } },
      radar: {
        indicator: pf.radar.dimensions.map(d => ({ name: d, max: 100 })),
        radius: '62%', center: ['78%', '46%'], splitNumber: 4,
        axisName: { fontSize: 10, color: '#6b7280' },
        splitArea: { areaStyle: { color: ['#fff', '#f8faff'] } },
      },
      series: [
        { name: 'GPA 趋势', type: 'line', smooth: true, symbolSize: 7, data: pf.gpaTrend.map(t => t.gpa),
          lineStyle: { width: 3, color: '#6366f1' }, itemStyle: { color: '#6366f1' },
          areaStyle: { color: { type: 'linear', x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: 'rgba(99,102,241,.25)' }, { offset: 1, color: 'rgba(99,102,241,0)' }] } } },
        { name: '知识结构', type: 'radar', data: [{ value: pf.radar.values, name: '得分' }],
          areaStyle: { color: 'rgba(14,165,233,.25)' }, lineStyle: { color: '#0ea5e9', width: 2 }, itemStyle: { color: '#0ea5e9' } },
      ],
    });
  }

  /* ---------------- 智能推荐 ---------------- */
  async function loadRecommend() {
    const box = document.getElementById('recList');
    const rec = await API.get('/innovation/recommend', { params: { studentId } });
    if (!rec.length) {
      box.innerHTML = '<div class="empty"><p>暂无可推荐课程</p></div>';
      return;
    }
    box.innerHTML = rec.map((r, i) => `
      <div class="rec-item">
        <div class="rec-rank">${i + 1}</div>
        <div class="rec-main">
          <div class="rec-title"><h4>${esc(r.courseName)} <span style="font-size:11px;color:var(--text-3);font-family:Consolas,monospace">${esc(r.courseCode)} · ${r.credits} 学分</span></h4>
            <span class="match-score">匹配 ${r.matchScore}%</span></div>
          <div class="match-bar"><i style="width:${r.matchScore}%"></i></div>
          <ul class="rec-reasons">${r.reasons.map(rs => `<li>${esc(rs)}</li>`).join('')}</ul>
        </div>
      </div>`).join('');
  }

  /* ---------------- AI 学业助手 ---------------- */
  const QUICK = ['我下学期该选哪些课？', '我的学业状态怎么样？', '我需要重修哪些课程？'];
  const log = () => document.getElementById('chatLog');

  function addMsg(text, who) {
    const div = document.createElement('div');
    div.className = 'chat-msg ' + who;
    div.innerHTML = `<div class="mini-av">${who === 'user' ? esc((user.realName || '我').slice(0, 1)) : 'AI'}</div>
      <div class="bubble">${esc(text)}</div>`;
    log().appendChild(div);
    log().scrollTop = log().scrollHeight;
    return div;
  }

  async function ask(question) {
    if (!question.trim()) return;
    addMsg(question, 'user');
    const thinking = addMsg('正在分析你的学业数据…', 'bot');
    try {
      const res = await API.post('/innovation/advice', { question, studentId });
      thinking.querySelector('.bubble').textContent = res.answer;
      log().scrollTop = log().scrollHeight;
      const tip = document.getElementById('degradeTip');
      if (res.degraded) {
        tip.textContent = '当前由离线规则引擎生成建议（未连接本地模型）；启动 Ollama 后会自动切换为本地 Qwen2.5-0.5B。';
      } else {
        tip.textContent = '由本地模型 ' + (res.engine || '').replace('OLLAMA:', '')
          + ' 生成，上下文为你的真实 GPA、学分、选课与推荐数据（完全离线，无需 API Key）。';
      }
    } catch (e) {
      thinking.querySelector('.bubble').textContent = '服务暂不可用，请稍后再试。';
    }
  }

  document.getElementById('chatQs').innerHTML = QUICK.map(q =>
    `<button class="btn btn-ghost btn-sm">${esc(q)}</button>`).join('');
  document.getElementById('chatQs').addEventListener('click', e => {
    const b = e.target.closest('button');
    if (b) ask(b.textContent);
  });
  document.getElementById('chatSend').addEventListener('click', () => {
    const input = document.getElementById('chatInput');
    ask(input.value);
    input.value = '';
  });
  document.getElementById('chatInput').addEventListener('keydown', e => {
    if (e.key === 'Enter') { ask(e.target.value); e.target.value = ''; }
  });

  /* ---------------- 启动 ---------------- */
  addMsg(`你好，${esc(user.realName || '同学')}！我是你的 AI 学业助手，可以基于你的成绩与选课记录给出建议。`, 'bot');
  loadProfile().catch(e => console.error(e));
  loadRecommend().catch(e => console.error(e));
})();
