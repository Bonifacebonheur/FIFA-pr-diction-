/* FIFA VIRTUAL PREDICTOR PRO — Application PWA installable (zéro CDN externe, XSS-safe) */
(function () {
  'use strict';

  const STORAGE_KEYS = {
    config: 'fvp_config_v1',
    livePreds: 'fvp_live_predictions_v1',
    demoPreds: 'fvp_demo_predictions_v1',
    installDismissed: 'fvp_install_dismissed_v1'
  };

  const VIEW_TITLES = {
    home: 'Accueil — Matchs FIFA Virtuels',
    matches: 'Matchs à venir & Résultats',
    teams: 'Analyse historique des équipes',
    history: 'Historique & Tableau de bord',
    settings: 'Configuration API & Mode Démo'
  };

  // Clé API saisie manuellement gardée uniquement en mémoire de session (jamais persistée en localStorage)
  let sessionApiKey = '';
  let deferredInstallPrompt = null;

  const state = {
    config: loadConfig(),
    currentView: 'home',
    matchTab: 'upcoming',
    upcoming: [],
    finished: [],
    teams: [],
    inlinePreds: {},
    history: [],
    dashboard: null
  };

  function escapeHtml(val) {
    if (val === null || val === undefined) return '';
    return String(val)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function formatDate(ms) {
    try {
      return new Date(Number(ms)).toLocaleString('fr-FR', {
        day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit'
      });
    } catch {
      return '--';
    }
  }

  function fmtPct(v) {
    return typeof v === 'number' ? `${v.toFixed(1)}%` : '--';
  }

  function loadConfig() {
    const defaults = {
      provider: 'betsapi',
      demoMode: false,
      minHistoryMatches: 5,
      betsapiLeagueId: '',
      apiFootballLeagueId: '',
      apiFootballSeason: String(new Date().getFullYear()),
      customUpcomingUrl: '',
      customResultsUrl: '',
      customAuthHeader: 'x-api-key'
    };
    try {
      const raw = JSON.parse(localStorage.getItem(STORAGE_KEYS.config) || '{}');
      return { ...defaults, ...raw };
    } catch {
      return defaults;
    }
  }

  function saveConfig(cfg) {
    state.config = cfg;
    localStorage.setItem(STORAGE_KEYS.config, JSON.stringify(cfg));
  }

  function getPredKey(isDemo) {
    return isDemo ? STORAGE_KEYS.demoPreds : STORAGE_KEYS.livePreds;
  }

  function loadPredictions(isDemo) {
    try {
      const list = JSON.parse(localStorage.getItem(getPredKey(isDemo)) || '[]');
      return Array.isArray(list) ? list : [];
    } catch {
      return [];
    }
  }

  function savePredictions(isDemo, list) {
    localStorage.setItem(getPredKey(isDemo), JSON.stringify(list));
  }

  function showAlert(msg, type = 'info') {
    const box = document.getElementById('alertBox');
    document.getElementById('alertText').textContent = msg;
    box.className = `alert ${type}`;
    box.classList.remove('hidden');
  }

  function hideAlert() {
    document.getElementById('alertBox').classList.add('hidden');
  }

  function switchView(view) {
    state.currentView = view;
    document.querySelectorAll('.view').forEach((v) => v.classList.remove('active'));
    const target = document.getElementById(`view-${view}`);
    if (target) target.classList.add('active');
    document.querySelectorAll('.nav-btn').forEach((b) => {
      b.classList.toggle('active', b.dataset.view === view);
    });
    document.getElementById('pageTitle').textContent = VIEW_TITLES[view] || '';
    if (view === 'history') renderHistory();
    if (view === 'teams') renderTeams();
  }

  function updateModeBadges() {
    const isDemo = state.config.demoMode;
    const text = isDemo ? 'MODE DÉMO • Isolé' : `MODE RÉEL • ${state.config.provider.toUpperCase()}`;
    ['sidebarModePill', 'heroModePill'].forEach((id) => {
      const el = document.getElementById(id);
      if (!el) return;
      el.textContent = text;
      el.className = `mode-pill ${isDemo ? 'demo' : 'live'}`;
    });
    document.getElementById('dashboardModeNote').textContent = isDemo
      ? 'Espace Démonstration isolé des vraies statistiques'
      : 'Statistiques réelles vérifiées';
  }

  function toggleProviderOpts(provider) {
    document.getElementById('optsBetsapi').classList.toggle('hidden', provider !== 'betsapi');
    document.getElementById('optsApifootball').classList.toggle('hidden', provider !== 'apifootball');
    document.getElementById('optsCustom').classList.toggle('hidden', provider !== 'custom');
  }

  function syncSettingsForm() {
    const c = state.config;
    document.getElementById('demoToggle').checked = c.demoMode;
    document.getElementById('providerSelect').value = c.provider;
    toggleProviderOpts(c.provider);
    document.getElementById('betsapiLeagueInput').value = c.betsapiLeagueId || '';
    document.getElementById('apiFootballLeagueInput').value = c.apiFootballLeagueId || '';
    document.getElementById('apiFootballSeasonInput').value = c.apiFootballSeason || String(new Date().getFullYear());
    document.getElementById('customUpcomingInput').value = c.customUpcomingUrl || '';
    document.getElementById('customResultsInput').value = c.customResultsUrl || '';
    document.getElementById('customHeaderInput').value = c.customAuthHeader || 'x-api-key';
    document.getElementById('minHistoryInput').value = c.minHistoryMatches || 5;
  }

  async function fetchMatchesFromProxy() {
    const c = state.config;
    const headers = { 'Content-Type': 'application/json' };
    if (sessionApiKey) {
      headers['x-user-api-key'] = sessionApiKey;
    }
    const res = await fetch('/api/proxy', {
      method: 'POST',
      headers,
      body: JSON.stringify({
        provider: c.provider,
        betsapiLeagueId: c.betsapiLeagueId,
        apiFootballLeagueId: c.apiFootballLeagueId,
        apiFootballSeason: c.apiFootballSeason,
        customUpcomingUrl: c.customUpcomingUrl,
        customResultsUrl: c.customResultsUrl,
        customAuthHeader: c.customAuthHeader
      })
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
      throw new Error(data.error || `Erreur serveur HTTP ${res.status}`);
    }
    return data;
  }

  function seedDemoEvaluatedIfEmpty(dataset) {
    const existing = loadPredictions(true);
    if (existing.length > 0) return;

    const demoIds = ['demo_s1', 'demo_s2', 'demo_s3'];
    const targets = dataset.finished.filter((m) => demoIds.includes(m.id));
    const base = dataset.finished.filter((m) => !demoIds.includes(m.id));
    const seeded = [];

    targets.forEach((m, idx) => {
      const pred = window.FvpEngine.generatePrediction(m, base, 3, true);
      if (!pred.sufficientData) return;
      pred.createdAtMillis = Date.now() - (3 - idx) * 600000;
      const settled = window.FvpEngine.settleSinglePrediction(pred, m) || pred;
      seeded.unshift(settled);
    });

    if (seeded.length > 0) savePredictions(true, seeded);
  }

  function reconcilePredictions(isDemo, finished) {
    const byId = new Map(finished.map((m) => [m.id, m]));
    const list = loadPredictions(isDemo);
    let settledNow = 0;

    const updated = list.map((p) => {
      if (p.isSettled) return p;
      const match = byId.get(p.matchId);
      if (!match) return p;
      const settled = window.FvpEngine.settleSinglePrediction(p, match);
      if (settled) {
        settledNow++;
        return settled;
      }
      return p;
    });

    if (settledNow > 0) savePredictions(isDemo, updated);
    state.history = updated;
    state.dashboard = window.FvpEngine.computeDashboardMetrics(updated);
    state.inlinePreds = {};
    updated.forEach((p) => { state.inlinePreds[p.matchId] = p; });
    return settledNow;
  }

  async function refreshAll(seedDemo = false) {
    hideAlert();
    updateModeBadges();
    const isDemo = state.config.demoMode;

    try {
      const dataset = isDemo ? window.FvpEngine.buildDemoDataset() : await fetchMatchesFromProxy();
      state.upcoming = dataset.upcoming || [];
      state.finished = dataset.finished || [];

      const teamSet = new Set();
      [...state.upcoming, ...state.finished].forEach((m) => {
        if (m.homeTeam) teamSet.add(m.homeTeam);
        if (m.awayTeam) teamSet.add(m.awayTeam);
      });
      state.teams = Array.from(teamSet).sort((a, b) => a.localeCompare(b));

      if (isDemo && seedDemo) seedDemoEvaluatedIfEmpty(dataset);
      const settledNow = reconcilePredictions(isDemo, state.finished);
      if (settledNow > 0) {
        showAlert(`${settledNow} prédiction(s) vérifiée(s) automatiquement avec les résultats finaux.`, 'success');
      }
    } catch (err) {
      state.upcoming = [];
      state.finished = [];
      state.teams = [];
      state.history = loadPredictions(isDemo);
      state.dashboard = window.FvpEngine.computeDashboardMetrics(state.history);
      showAlert(
        `API réelle indisponible : ${err.message}. Configurez API_KEY sur Netlify/Vercel ou activez le Mode Démonstration.`,
        'warning'
      );
    }

    renderHome();
    renderMatches();
    populateTeams();
    renderTeams();
    renderHistory();
  }

  function renderPredictionHtml(pred) {
    if (!pred) return '';
    if (!pred.sufficientData) {
      return `<div class="pred-box"><div class="chip bad">🛡 Prédiction bloquée : ${escapeHtml(pred.reason)}</div></div>`;
    }

    const p = pred.probabilities1X2;
    const gm = pred.goalsMarket;
    const ht = pred.halfTimePrediction;
    const hh = pred.highestHalfPrediction;
    const halfLabel = (c) => (c === 'FIRST_HALF' ? '1ère mi-temps' : c === 'SECOND_HALF' ? '2ème mi-temps' : 'Égalité (1MT = 2MT)');

    return `
      <div class="pred-box">
        <div class="prob-grid">
          <div class="prob-tile ${pred.predicted1X2 === 'HOME' ? 'top-home' : ''}">
            <small>1 (Dom.)</small><strong>${fmtPct(p.home)}</strong>
          </div>
          <div class="prob-tile ${pred.predicted1X2 === 'DRAW' ? 'top-draw' : ''}">
            <small>X (Nul)</small><strong>${fmtPct(p.draw)}</strong>
          </div>
          <div class="prob-tile ${pred.predicted1X2 === 'AWAY' ? 'top-away' : ''}">
            <small>2 (Ext.)</small><strong>${fmtPct(p.away)}</strong>
          </div>
        </div>
        <div class="dist-bar" aria-hidden="true">
          <span style="width:${p.home}%; background:#10B981;"></span>
          <span style="width:${p.draw}%; background:#38BDF8;"></span>
          <span style="width:${p.away}%; background:#A78BFA;"></span>
        </div>
        <div class="chip-row">
          <span class="chip violet">Exact : ${escapeHtml(pred.exactScore.predicted)} (${fmtPct(pred.exactScore.probability)})</span>
          <span class="chip ${gm.predictedOver15 ? 'good' : ''}">O1.5 : ${fmtPct(gm.over15Prob)}</span>
          <span class="chip ${gm.predictedOver25 ? 'good' : ''}">O2.5 : ${fmtPct(gm.over25Prob)}</span>
          <span class="chip ${gm.predictedUnder25 ? 'cyan' : ''}">U2.5 : ${fmtPct(gm.under25Prob)}</span>
        </div>
        ${ht?.available ? `
          <div class="half-grid">
            <div class="half-box">
              1ère Mi-temps<br /><strong>${ht.firstHalf.predictedTotal} buts</strong> <span class="muted">(esp. ${ht.firstHalf.expectedTotal})</span><br />
              <span class="muted">O0.5 : ${fmtPct(ht.firstHalf.over05Prob)} • O1.5 : ${fmtPct(ht.firstHalf.over15Prob)}</span>
            </div>
            <div class="half-box">
              2ème Mi-temps<br /><strong>${ht.secondHalf.predictedTotal} buts</strong> <span class="muted">(esp. ${ht.secondHalf.expectedTotal})</span><br />
              <span class="muted">O0.5 : ${fmtPct(ht.secondHalf.over05Prob)} • O1.5 : ${fmtPct(ht.secondHalf.over15Prob)}</span>
            </div>
          </div>
          <div class="chip cyan">⏱ Mi-temps la plus prolifique : ${halfLabel(hh.predicted)} (1MT ${fmtPct(hh.probabilities.firstHalf)} • 2MT ${fmtPct(hh.probabilities.secondHalf)} • Égal ${fmtPct(hh.probabilities.equal)})</div>
        ` : `<span class="muted">Données de mi-temps absentes de l'API — aucune estimation inventée.</span>`}
        <span class="muted">Top scores : ${pred.exactScore.topScores.map((s) => `${escapeHtml(s.score)} (${fmtPct(s.probability)})`).join(' • ')}</span>
      </div>
    `;
  }

  function renderHome() {
    const acc = state.dashboard?.outcome1X2;
    const accText = acc && acc.total > 0 ? fmtPct(acc.rate) : '--';
    const accSub = acc && acc.total > 0 ? `${acc.hits}/${acc.total} vérifiées` : '0 vérifiée';

    document.getElementById('kpiUpcoming').textContent = String(state.upcoming.length);
    document.getElementById('kpiFinished').textContent = String(state.finished.length);
    document.getElementById('kpiAccuracy').textContent = accText;
    document.getElementById('kpiAccuracySub').textContent = accSub;
    document.getElementById('kpiMinMatches').textContent = `${state.config.minHistoryMatches} m.`;
    document.getElementById('heroSubtitle').textContent = `${state.upcoming.length} match(s) à venir • Réussite 1X2 : ${accText}`;

    const container = document.getElementById('homeUpcomingList');
    if (state.upcoming.length === 0) {
      container.innerHTML = `
        <div class="card" style="text-align:center;">
          <h4 style="margin-bottom:6px;">Aucun match chargé</h4>
          <p class="muted" style="margin-bottom:14px;">Activez le Mode Démonstration pour tester immédiatement, ou configurez votre API serveur dans l'onglet API.</p>
          <div class="stack-sm">
            <button id="emptyDemoBtn" class="btn btn-primary btn-full">Activer le Mode Démonstration</button>
            <button id="emptySettingsBtn" class="btn btn-secondary btn-full">Configurer l'API</button>
          </div>
        </div>
      `;
      document.getElementById('emptyDemoBtn').addEventListener('click', () => {
        saveConfig({ ...state.config, demoMode: true });
        syncSettingsForm();
        refreshAll(true);
      });
      document.getElementById('emptySettingsBtn').addEventListener('click', () => switchView('settings'));
      return;
    }

    container.innerHTML = state.upcoming.map((m) => {
      const pred = state.inlinePreds[m.id];
      return `
        <article class="match-card">
          <div class="match-meta">
            <span class="match-league">${escapeHtml(m.league)}</span>
            <span>${escapeHtml(formatDate(m.kickoffMillis))}</span>
          </div>
          <div class="match-teams">
            <span>${escapeHtml(m.homeTeam)}</span>
            <span class="vs-pill">VS</span>
            <span style="text-align:right;">${escapeHtml(m.awayTeam)}</span>
          </div>
          <div id="pred-slot-${escapeHtml(m.id)}">${pred ? renderPredictionHtml(pred) : ''}</div>
          <button class="btn ${pred ? 'btn-secondary' : 'btn-primary'} btn-full predict-btn" data-id="${escapeHtml(m.id)}">
            ${pred ? '↻ Recalculer la prédiction' : '⚡ Analyser & Prédire'}
          </button>
        </article>
      `;
    }).join('');

    container.querySelectorAll('.predict-btn').forEach((btn) => {
      btn.addEventListener('click', () => handlePredict(btn.dataset.id));
    });
  }

  function handlePredict(matchId) {
    const match = state.upcoming.find((m) => m.id === matchId);
    if (!match) return;
    const isDemo = state.config.demoMode;
    const pred = window.FvpEngine.generatePrediction(match, state.finished, state.config.minHistoryMatches, isDemo);
    state.inlinePreds[matchId] = pred;

    if (pred.sufficientData) {
      const list = loadPredictions(isDemo);
      const idx = list.findIndex((p) => p.matchId === matchId);
      if (idx >= 0) {
        if (!list[idx].isSettled) list[idx] = pred;
      } else {
        list.unshift(pred);
      }
      savePredictions(isDemo, list);
      state.history = list;
      state.dashboard = window.FvpEngine.computeDashboardMetrics(list);
      showAlert(`Prédiction calculée pour ${match.homeTeam} vs ${match.awayTeam}.`, 'success');
    } else {
      showAlert(pred.reason, 'warning');
    }

    renderHome();
    renderHistory();
  }

  function renderMatches() {
    document.getElementById('tabUpcomingBtn').textContent = `À venir (${state.upcoming.length})`;
    document.getElementById('tabFinishedBtn').textContent = `Résultats (${state.finished.length})`;
    const q = document.getElementById('matchSearchInput').value.trim().toLowerCase();
    const src = state.matchTab === 'upcoming' ? state.upcoming : state.finished;
    const filtered = q ? src.filter((m) => `${m.homeTeam} ${m.awayTeam} ${m.league}`.toLowerCase().includes(q)) : src;

    const container = document.getElementById('matchesList');
    if (filtered.length === 0) {
      container.innerHTML = `<div class="card muted">Aucun match trouvé.</div>`;
      return;
    }

    container.innerHTML = filtered.map((m) => `
      <article class="match-card">
        <div class="match-meta">
          <span class="match-league">${escapeHtml(m.league)}</span>
          <span>${escapeHtml(formatDate(m.kickoffMillis))}</span>
        </div>
        <div style="display:flex; justify-content:space-between; align-items:center; gap:12px;">
          <div style="display:flex; flex-direction:column; gap:2px;">
            <strong>${escapeHtml(m.homeTeam)}</strong>
            <strong>${escapeHtml(m.awayTeam)}</strong>
          </div>
          ${m.status === 'FINISHED' && m.scoreFT ? `
            <div class="score-badge">
              <strong>${m.scoreFT.home} - ${m.scoreFT.away}</strong>
              ${m.scoreHT ? `<span>MT ${m.scoreHT.home}-${m.scoreHT.away}</span>` : ''}
            </div>
          ` : `
            <button class="btn btn-primary btn-sm quick-pred" data-id="${escapeHtml(m.id)}">Prédire</button>
          `}
        </div>
      </article>
    `).join('');

    container.querySelectorAll('.quick-pred').forEach((btn) => {
      btn.addEventListener('click', () => {
        switchView('home');
        handlePredict(btn.dataset.id);
      });
    });
  }

  function populateTeams() {
    const selA = document.getElementById('teamASelect');
    const selB = document.getElementById('teamBSelect');
    const prevA = selA.value;
    const prevB = selB.value;
    const opts = state.teams.map((t) => `<option value="${escapeHtml(t)}">${escapeHtml(t)}</option>`).join('');
    selA.innerHTML = opts || '<option value="">Aucune équipe</option>';
    selB.innerHTML = `<option value="">-- Aucune --</option>${opts}`;
    if (prevA && state.teams.includes(prevA)) selA.value = prevA;
    if (prevB && state.teams.includes(prevB)) selB.value = prevB;
    else if (state.teams.length > 1) selB.value = state.teams[1];
  }

  function renderTeamCard(s) {
    return `
      <div class="card">
        <strong style="font-size:1.05rem; color:#34D399;">${escapeHtml(s.teamName)}</strong>
        <p class="muted">${s.totalMatches} match(s) • ${s.wins}V / ${s.draws}N / ${s.losses}D (${fmtPct(s.winRate)})</p>
        <div class="form-badges">
          ${s.form.map((f) => `<span class="f-badge f-${f}">${f}</span>`).join('')}
        </div>
        <div class="kpi-grid" style="grid-template-columns:1fr 1fr; margin-bottom:0;">
          <div class="kpi-card"><span class="kpi-label">Marqués / m.</span><strong class="kpi-val plain">${s.avgScoredFT}</strong></div>
          <div class="kpi-card"><span class="kpi-label">Encaissés / m.</span><strong class="kpi-val plain">${s.avgConcededFT}</strong></div>
          <div class="kpi-card"><span class="kpi-label">1MT / 2MT m.</span><strong class="kpi-val cyan">${s.avgScored1H ?? 'N/D'} / ${s.avgScored2H ?? 'N/D'}</strong></div>
          <div class="kpi-card"><span class="kpi-label">O1.5 / O2.5</span><strong class="kpi-val violet">${Math.round(s.over15Rate)}% / ${Math.round(s.over25Rate)}%</strong></div>
        </div>
      </div>
    `;
  }

  function renderTeams() {
    const teamA = document.getElementById('teamASelect').value;
    const teamB = document.getElementById('teamBSelect').value;
    const container = document.getElementById('teamCardsContainer');
    if (!teamA) {
      container.innerHTML = `<div class="card muted">Chargez des matchs pour analyser les équipes.</div>`;
      return;
    }
    const statsA = window.FvpEngine.analyzeTeamPerformance(teamA, state.finished);
    const statsB = teamB ? window.FvpEngine.analyzeTeamPerformance(teamB, state.finished) : null;
    container.innerHTML = renderTeamCard(statsA) + (statsB ? renderTeamCard(statsB) : '');

    const groups = [
      { label: '1ère MT', values: [statsA.avgScored1H || 0, statsA.avgConceded1H || 0, ...(statsB ? [statsB.avgScored1H || 0] : [])] },
      { label: '2ème MT', values: [statsA.avgScored2H || 0, statsA.avgConceded2H || 0, ...(statsB ? [statsB.avgScored2H || 0] : [])] },
      { label: 'Complet', values: [statsA.avgScoredFT, statsA.avgConcededFT, ...(statsB ? [statsB.avgScoredFT] : [])] }
    ];
    drawGroupedBarChart(document.getElementById('teamHalvesCanvas'), groups, ['#3B82F6', '#EF4444', '#10B981']);
  }

  function drawBarChart(canvas, items) {
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    const w = canvas.width;
    const h = canvas.height;
    ctx.clearRect(0, 0, w, h);

    const padBottom = 42;
    const padTop = 24;
    const chartH = h - padBottom - padTop;

    ctx.strokeStyle = '#1C273D';
    ctx.lineWidth = 1;
    for (let i = 0; i <= 4; i++) {
      const y = padTop + chartH * (1 - i / 4);
      ctx.beginPath();
      ctx.moveTo(8, y);
      ctx.lineTo(w - 8, y);
      ctx.stroke();
    }

    const slotW = (w - 16) / items.length;
    const barW = slotW * 0.56;
    ctx.textAlign = 'center';
    items.forEach((item, idx) => {
      const pct = Math.max(0, Math.min(100, item.value || 0));
      const bh = Math.max(pct > 0 ? 4 : 2, chartH * (pct / 100));
      const x = 8 + idx * slotW + (slotW - barW) / 2;
      const y = padTop + chartH - bh;

      ctx.fillStyle = 'rgba(38, 51, 77, 0.35)';
      ctx.fillRect(x, padTop, barW, chartH);

      ctx.fillStyle = item.color;
      ctx.fillRect(x, y, barW, bh);

      ctx.font = 'bold 13px sans-serif';
      ctx.fillStyle = item.color;
      ctx.fillText(`${Math.round(pct)}%`, x + barW / 2, h - 22);

      ctx.font = '12px sans-serif';
      ctx.fillStyle = '#94A3B8';
      ctx.fillText(item.label, x + barW / 2, h - 6);
    });
  }

  function drawGroupedBarChart(canvas, groups, colors) {
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    const w = canvas.width;
    const h = canvas.height;
    ctx.clearRect(0, 0, w, h);

    const maxVal = Math.max(1, ...groups.flatMap((g) => g.values));
    const padBottom = 32;
    const padTop = 18;
    const chartH = h - padBottom - padTop;

    ctx.strokeStyle = '#1C273D';
    for (let i = 0; i <= 3; i++) {
      const y = padTop + chartH * (1 - i / 3);
      ctx.beginPath();
      ctx.moveTo(8, y);
      ctx.lineTo(w - 8, y);
      ctx.stroke();
    }

    const slotW = (w - 16) / groups.length;
    ctx.textAlign = 'center';
    groups.forEach((g, gi) => {
      const count = g.values.length;
      const gw = slotW * 0.68;
      const gap = 8;
      const bw = (gw - gap * (count - 1)) / count;
      const sx = 8 + gi * slotW + (slotW - gw) / 2;

      g.values.forEach((val, si) => {
        const bh = Math.max(val > 0 ? 4 : 2, chartH * (val / maxVal));
        ctx.fillStyle = colors[si % colors.length];
        ctx.fillRect(sx + si * (bw + gap), padTop + chartH - bh, bw, bh);
      });

      ctx.font = 'bold 13px sans-serif';
      ctx.fillStyle = '#94A3B8';
      ctx.fillText(g.label, 8 + gi * slotW + slotW / 2, h - 10);
    });
  }

  function drawLineChart(canvas, points) {
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    const w = canvas.width;
    const h = canvas.height;
    ctx.clearRect(0, 0, w, h);

    const padX = 20;
    const padTop = 20;
    const padBottom = 28;
    const chartH = h - padTop - padBottom;
    const chartW = w - padX * 2;

    ctx.strokeStyle = '#1C273D';
    for (let i = 0; i <= 4; i++) {
      const y = padTop + chartH * (1 - i / 4);
      ctx.beginPath();
      ctx.moveTo(padX, y);
      ctx.lineTo(w - padX, y);
      ctx.stroke();
    }

    if (!points || points.length === 0) {
      ctx.fillStyle = '#64748B';
      ctx.textAlign = 'center';
      ctx.font = '14px sans-serif';
      ctx.fillText('En attente de prédictions vérifiées', w / 2, h / 2);
      return;
    }

    const coords = points.map((pt, idx) => ({
      x: points.length === 1 ? w / 2 : padX + (idx / (points.length - 1)) * chartW,
      y: padTop + chartH * (1 - Math.max(0, Math.min(100, pt.accuracy1X2)) / 100)
    }));

    if (coords.length >= 2) {
      ctx.beginPath();
      ctx.moveTo(coords[0].x, h - padBottom);
      coords.forEach((c) => ctx.lineTo(c.x, c.y));
      ctx.lineTo(coords[coords.length - 1].x, h - padBottom);
      ctx.closePath();
      ctx.fillStyle = 'rgba(16, 185, 129, 0.18)';
      ctx.fill();

      ctx.beginPath();
      ctx.moveTo(coords[0].x, coords[0].y);
      coords.slice(1).forEach((c) => ctx.lineTo(c.x, c.y));
      ctx.strokeStyle = '#10B981';
      ctx.lineWidth = 3;
      ctx.stroke();
    }

    coords.forEach((c) => {
      ctx.beginPath();
      ctx.arc(c.x, c.y, 5, 0, Math.PI * 2);
      ctx.fillStyle = '#10B981';
      ctx.fill();
      ctx.beginPath();
      ctx.arc(c.x, c.y, 2.5, 0, Math.PI * 2);
      ctx.fillStyle = '#070B14';
      ctx.fill();
    });
  }

  function renderHistory() {
    const d = state.dashboard || window.FvpEngine.computeDashboardMetrics(state.history);
    const pair = (m) => (m && m.total > 0 ? { val: fmtPct(m.rate), sub: `${m.hits}/${m.total}` } : { val: '--', sub: '0 vér.' });
    const kpis = [
      { label: 'Total', val: String(d.totalPredictions), sub: `${d.settledPredictions} vér. / ${d.pendingPredictions} att.`, cls: 'plain' },
      { label: '1X2', ...pair(d.outcome1X2), cls: '' },
      { label: 'Over 1.5', ...pair(d.over15), cls: 'cyan' },
      { label: 'Over 2.5', ...pair(d.over25), cls: 'cyan' },
      { label: 'Under 2.5', ...pair(d.under25), cls: 'amber' },
      { label: 'Score Exact', ...pair(d.exactScore), cls: 'violet' },
      { label: 'MT + élevée', ...pair(d.highestHalf), cls: 'rose' },
      { label: '1MT / 2MT', val: `${d.firstHalfTotal.total ? Math.round(d.firstHalfTotal.rate) + '%' : '--'} / ${d.secondHalfTotal.total ? Math.round(d.secondHalfTotal.rate) + '%' : '--'}`, sub: 'Exactitude', cls: '' }
    ];

    document.getElementById('dashboardKpis').innerHTML = kpis.map((k) => `
      <div class="kpi-card">
        <span class="kpi-label">${escapeHtml(k.label)}</span>
        <strong class="kpi-val ${k.cls}">${escapeHtml(k.val)}</strong>
        <span class="kpi-sub">${escapeHtml(k.sub)}</span>
      </div>
    `).join('');

    drawBarChart(document.getElementById('marketAccuracyCanvas'), [
      { label: '1X2', value: d.outcome1X2.rate || 0, color: '#3B82F6' },
      { label: 'O1.5', value: d.over15.rate || 0, color: '#10B981' },
      { label: 'O2.5', value: d.over25.rate || 0, color: '#38BDF8' },
      { label: 'U2.5', value: d.under25.rate || 0, color: '#F59E0B' },
      { label: 'Exact', value: d.exactScore.rate || 0, color: '#A78BFA' },
      { label: 'MT+', value: d.highestHalf.rate || 0, color: '#EC4899' }
    ]);

    drawLineChart(document.getElementById('timelineCanvas'), d.timeline);

    document.getElementById('historyCountTitle').textContent = `Historique complet (${state.history.length})`;
    const listEl = document.getElementById('historyList');
    if (state.history.length === 0) {
      listEl.innerHTML = `<div class="card muted">Aucune prédiction enregistrée dans cet espace.</div>`;
      return;
    }

    listEl.innerHTML = state.history.map((p) => {
      const ev = p.evaluation;
      const chip = (label, ok) => `<span class="chip ${ok ? 'good' : 'bad'}">${ok ? '✓' : '✕'} ${label}</span>`;
      return `
        <article class="match-card">
          <div class="match-meta">
            <strong style="color:#F1F5F9;">${escapeHtml(p.homeTeam)} vs ${escapeHtml(p.awayTeam)}</strong>
            <span>${escapeHtml(formatDate(p.kickoffMillis))}</span>
          </div>
          <div style="display:flex; justify-content:space-between; align-items:center;">
            <span class="muted">1X2 : ${escapeHtml(p.predicted1X2)} • Exact : ${escapeHtml(p.exactScore?.predicted)}</span>
            ${p.isSettled && p.actualResult
              ? `<strong style="color:#34D399;">Réel : ${escapeHtml(p.actualResult.scoreFT)}</strong>`
              : `<span class="chip">En attente</span>`}
          </div>
          ${ev ? `<div class="chip-row">
            ${chip('1X2', ev.correct1X2)}
            ${chip('O1.5', ev.correctOver15)}
            ${chip('O2.5', ev.correctOver25)}
            ${chip('U2.5', ev.correctUnder25)}
            ${chip('Exact', ev.correctExactScore)}
            ${typeof ev.correctHighestHalf === 'boolean' ? chip('MT+', ev.correctHighestHalf) : ''}
          </div>` : ''}
        </article>
      `;
    }).join('');
  }

  // Install Banner Logic (Android Chrome beforeinstallprompt + Safari iOS instructions)
  function initInstallPrompt() {
    const isStandalone = window.matchMedia('(display-mode: standalone)').matches || window.navigator.standalone === true;
    if (isStandalone || localStorage.getItem(STORAGE_KEYS.installDismissed) === '1') return;

    const banner = document.getElementById('installBanner');
    const title = document.getElementById('installBannerTitle');
    const desc = document.getElementById('installBannerDesc');
    const actionBtn = document.getElementById('installActionBtn');

    const ua = window.navigator.userAgent;
    const isIOS = /iPad|iPhone|iPod/.test(ua) && !window.MSStream;
    const isSafari = /^((?!chrome|android).)*safari/i.test(ua);

    if (isIOS && isSafari) {
      title.textContent = 'Installer sur iPhone / iPad';
      desc.textContent = 'Touchez le bouton Partager (□↑) en bas de Safari, puis « Sur l’écran d’accueil ».';
      actionBtn.classList.add('hidden');
      banner.classList.remove('hidden');
    }

    window.addEventListener('beforeinstallprompt', (e) => {
      e.preventDefault();
      deferredInstallPrompt = e;
      title.textContent = 'Installer FIFA Predictor Pro';
      desc.textContent = 'Installation instantanée sur votre écran d’accueil sans magasin d’applications.';
      actionBtn.classList.remove('hidden');
      banner.classList.remove('hidden');
    });

    actionBtn.addEventListener('click', async () => {
      if (!deferredInstallPrompt) return;
      deferredInstallPrompt.prompt();
      await deferredInstallPrompt.userChoice;
      deferredInstallPrompt = null;
      banner.classList.add('hidden');
    });

    document.getElementById('installDismissBtn').addEventListener('click', () => {
      localStorage.setItem(STORAGE_KEYS.installDismissed, '1');
      banner.classList.add('hidden');
    });
  }

  // Service Worker registration
  function registerServiceWorker() {
    if (!('serviceWorker' in navigator)) return;
    window.addEventListener('load', () => {
      navigator.serviceWorker.register('/sw.js', { scope: '/' })
        .then((reg) => {
          reg.addEventListener('updatefound', () => {
            const worker = reg.installing;
            if (!worker) return;
            worker.addEventListener('statechange', () => {
              if (worker.state === 'installed' && navigator.serviceWorker.controller) {
                worker.postMessage({ type: 'SKIP_WAITING' });
              }
            });
          });
        })
        .catch(() => { /* silent offline fallback */ });
    });
  }

  // Wire events
  document.querySelectorAll('.nav-btn').forEach((btn) => {
    btn.addEventListener('click', () => switchView(btn.dataset.view));
  });
  document.getElementById('refreshBtn').addEventListener('click', () => refreshAll(state.config.demoMode));
  document.getElementById('reconcileBtn').addEventListener('click', () => refreshAll(false));
  document.getElementById('alertCloseBtn').addEventListener('click', hideAlert);

  document.querySelectorAll('[data-matchtab]').forEach((btn) => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('[data-matchtab]').forEach((b) => b.classList.remove('active'));
      btn.classList.add('active');
      state.matchTab = btn.dataset.matchtab;
      renderMatches();
    });
  });
  document.getElementById('matchSearchInput').addEventListener('input', renderMatches);
  document.getElementById('teamASelect').addEventListener('change', renderTeams);
  document.getElementById('teamBSelect').addEventListener('change', renderTeams);
  document.getElementById('providerSelect').addEventListener('change', (e) => toggleProviderOpts(e.target.value));

  document.getElementById('demoToggle').addEventListener('change', (e) => {
    saveConfig({ ...state.config, demoMode: e.target.checked });
    refreshAll(e.target.checked);
  });

  document.getElementById('resetDemoBtn').addEventListener('click', () => {
    savePredictions(true, []);
    if (state.config.demoMode) {
      state.history = [];
      state.inlinePreds = {};
      state.dashboard = window.FvpEngine.computeDashboardMetrics([]);
      renderHome();
      renderHistory();
    }
    showAlert('Historique du Mode Démonstration réinitialisé.', 'success');
  });

  document.getElementById('clearSessionKeyBtn').addEventListener('click', () => {
    sessionApiKey = '';
    document.getElementById('sessionKeyInput').value = '';
    showAlert('Clé API temporaire effacée de la mémoire.', 'info');
  });

  document.getElementById('configForm').addEventListener('submit', (e) => {
    e.preventDefault();
    const keyDraft = document.getElementById('sessionKeyInput').value.trim();
    if (keyDraft) sessionApiKey = keyDraft;
    document.getElementById('sessionKeyInput').value = '';

    saveConfig({
      ...state.config,
      provider: document.getElementById('providerSelect').value,
      minHistoryMatches: Math.max(3, Math.min(20, Number(document.getElementById('minHistoryInput').value) || 5)),
      betsapiLeagueId: document.getElementById('betsapiLeagueInput').value.trim(),
      apiFootballLeagueId: document.getElementById('apiFootballLeagueInput').value.trim(),
      apiFootballSeason: document.getElementById('apiFootballSeasonInput').value.trim(),
      customUpcomingUrl: document.getElementById('customUpcomingInput').value.trim(),
      customResultsUrl: document.getElementById('customResultsInput').value.trim(),
      customAuthHeader: document.getElementById('customHeaderInput').value.trim() || 'x-api-key'
    });
    showAlert('Configuration enregistrée. La clé temporaire reste uniquement en mémoire.', 'success');
    refreshAll(false);
  });

  document.getElementById('testConnBtn').addEventListener('click', async () => {
    try {
      if (state.config.demoMode) {
        const ds = window.FvpEngine.buildDemoDataset();
        showAlert(`Connexion réussie (MODE DÉMO) : ${ds.upcoming.length} à venir, ${ds.finished.length} terminés.`, 'success');
      } else {
        const ds = await fetchMatchesFromProxy();
        showAlert(`Connexion réussie (API RÉELLE) : ${ds.upcoming.length} à venir, ${ds.finished.length} terminés.`, 'success');
      }
    } catch (err) {
      showAlert(`Échec de connexion : ${err.message}`, 'error');
    }
  });

  // Init
  const initialHash = window.location.hash.replace('#', '');
  syncSettingsForm();
  initInstallPrompt();
  registerServiceWorker();
  if (VIEW_TITLES[initialHash]) switchView(initialHash);
  refreshAll(state.config.demoMode);
})();
