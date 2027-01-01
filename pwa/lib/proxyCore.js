/* Logique serveur partagée pour les proxies Netlify & Vercel (clés API protégées côté serveur) */
'use strict';

function parseScoreString(str) {
  if (!str || typeof str !== 'string') return null;
  const match = str.trim().match(/^(\d+)\s*[-:]\s*(\d+)$/);
  if (!match) return null;
  return { home: Number(match[1]), away: Number(match[2]) };
}

function isPrivateOrBlockedHostname(hostname) {
  const host = String(hostname || '').toLowerCase().replace(/^\[|\]$/g, '');
  if (!host || host === 'localhost' || host.endsWith('.localhost') || host.endsWith('.local')) return true;
  if (host === '::1' || host === '0.0.0.0' || host === '::') return true;
  if (host.startsWith('fc') || host.startsWith('fd') || host.startsWith('fe80:') || host.startsWith('::ffff:')) return true;
  const ipv4 = host.match(/^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/);
  if (ipv4) {
    const [a, b] = [Number(ipv4[1]), Number(ipv4[2])];
    if (a === 10 || a === 127 || a === 0) return true;
    if (a === 169 && b === 254) return true;
    if (a === 192 && b === 168) return true;
    if (a === 172 && b >= 16 && b <= 31) return true;
  }
  return false;
}

function assertSafeHttpsUrl(rawUrl) {
  let parsed;
  try {
    parsed = new URL(String(rawUrl || '').trim());
  } catch {
    throw new Error('URL invalide.');
  }
  if (parsed.protocol !== 'https:') {
    throw new Error('Seules les URL HTTPS sont autorisées.');
  }
  if (isPrivateOrBlockedHostname(parsed.hostname)) {
    throw new Error('Hôte non autorisé.');
  }
  return parsed.toString();
}

function sanitizeHeaderName(name) {
  const clean = String(name || 'x-api-key').trim();
  const allowed = ['x-api-key', 'authorization', 'x-apisports-key', 'x-rapidapi-key'];
  const match = allowed.find((h) => h.toLowerCase() === clean.toLowerCase());
  return match || 'x-api-key';
}

async function fetchJsonWithTimeout(url, headers = {}) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 15000);
  try {
    const res = await fetch(url, {
      headers: { Accept: 'application/json', ...headers },
      signal: controller.signal
    });
    if (!res.ok) throw new Error(`Erreur fournisseur HTTP ${res.status}`);
    return await res.json();
  } finally {
    clearTimeout(timer);
  }
}

async function fetchBetsApi(apiKey, leagueId) {
  if (!apiKey) throw new Error('Clé API BetsAPI manquante (configurez API_KEY côté serveur).');
  const buildUrl = (endpoint) => {
    const params = new URLSearchParams({ sport_id: '1', token: apiKey });
    if (leagueId) params.set('league_id', String(leagueId).trim());
    return `https://api.b365api.com/v3/events/${endpoint}?${params.toString()}`;
  };
  const [upJson, endJson] = await Promise.all([
    fetchJsonWithTimeout(buildUrl('upcoming')),
    fetchJsonWithTimeout(buildUrl('ended'))
  ]);
  if (upJson.success !== 1) throw new Error(upJson.error || 'Réponse BetsAPI invalide.');
  if (endJson.success !== 1) throw new Error(endJson.error || 'Réponse BetsAPI invalide.');

  const keep = (ev) => {
    if (leagueId) return true;
    const lg = String(ev.league?.name || '').toLowerCase();
    return lg.includes('esoccer') || lg.includes('fifa') || lg.includes('virtual');
  };
  const normalize = (raw, status) => {
    const scoreFT = status === 'FINISHED' ? parseScoreString(raw.ss) : null;
    const h1 = raw.scores?.['1'];
    const scoreHT = (status === 'FINISHED' && h1)
      ? { home: Number(h1.home), away: Number(h1.away) }
      : null;
    return {
      id: `betsapi_${raw.id}`,
      league: raw.league?.name || 'FIFA Virtual',
      kickoffMillis: raw.time ? Number(raw.time) * 1000 : Date.now(),
      status,
      homeTeam: raw.home?.name || 'Domicile',
      awayTeam: raw.away?.name || 'Extérieur',
      scoreFT,
      scoreHT
    };
  };

  return {
    upcoming: (upJson.results || []).filter(keep).map((r) => normalize(r, 'UPCOMING')),
    finished: (endJson.results || []).filter(keep).map((r) => normalize(r, 'FINISHED'))
  };
}

async function fetchApiFootball(apiKey, leagueId, season) {
  if (!apiKey) throw new Error('Clé API-Football manquante (configurez API_KEY côté serveur).');
  if (!leagueId) throw new Error('ID de ligue API-Football requis.');
  const base = 'https://v3.football.api-sports.io/fixtures';
  const yr = String(season || new Date().getFullYear()).trim();
  const headers = { 'x-apisports-key': apiKey };

  const [upJson, finJson] = await Promise.all([
    fetchJsonWithTimeout(`${base}?league=${encodeURIComponent(leagueId)}&season=${encodeURIComponent(yr)}&next=30`, headers),
    fetchJsonWithTimeout(`${base}?league=${encodeURIComponent(leagueId)}&season=${encodeURIComponent(yr)}&last=60`, headers)
  ]);

  const normalize = (item) => {
    const short = item.fixture?.status?.short || 'NS';
    const isFinished = ['FT', 'AET', 'PEN'].includes(short);
    const ftH = item.goals?.home;
    const ftA = item.goals?.away;
    const htH = item.score?.halftime?.home;
    const htA = item.score?.halftime?.away;
    return {
      id: `apifootball_${item.fixture?.id}`,
      league: item.league?.name || 'FIFA Virtual',
      kickoffMillis: item.fixture?.date ? Date.parse(item.fixture.date) : Date.now(),
      status: isFinished ? 'FINISHED' : 'UPCOMING',
      homeTeam: item.teams?.home?.name || 'Domicile',
      awayTeam: item.teams?.away?.name || 'Extérieur',
      scoreFT: (isFinished && typeof ftH === 'number' && typeof ftA === 'number') ? { home: ftH, away: ftA } : null,
      scoreHT: (isFinished && typeof htH === 'number' && typeof htA === 'number') ? { home: htH, away: htA } : null
    };
  };

  return {
    upcoming: (upJson.response || []).map(normalize),
    finished: (finJson.response || []).map(normalize)
  };
}

async function fetchCustomProvider(apiKey, upcomingUrl, resultsUrl, authHeaderName) {
  const safeUp = assertSafeHttpsUrl(upcomingUrl);
  const safeRes = assertSafeHttpsUrl(resultsUrl);
  const headers = {};
  if (apiKey) {
    const header = sanitizeHeaderName(authHeaderName);
    headers[header] = header.toLowerCase() === 'authorization' && !/^Bearer\s+/i.test(apiKey)
      ? `Bearer ${apiKey}`
      : apiKey;
  }
  const [upJson, resJson] = await Promise.all([
    fetchJsonWithTimeout(safeUp, headers),
    fetchJsonWithTimeout(safeRes, headers)
  ]);
  const extract = (j) => (Array.isArray(j) ? j : (j.matches || j.results || []));
  const normalize = (raw, fallback) => ({
    id: `custom_${raw.id}`,
    league: raw.league || 'FIFA Virtual',
    kickoffMillis: raw.kickoffMillis || (raw.kickoff ? Date.parse(raw.kickoff) : Date.now()),
    status: raw.status || fallback,
    homeTeam: raw.homeTeam || 'Domicile',
    awayTeam: raw.awayTeam || 'Extérieur',
    scoreFT: raw.scoreFT || parseScoreString(raw.score),
    scoreHT: raw.scoreHT || parseScoreString(raw.halftimeScore)
  });
  return {
    upcoming: extract(upJson).map((m) => normalize(m, 'UPCOMING')),
    finished: extract(resJson).map((m) => normalize(m, 'FINISHED'))
  };
}

async function handleProxyRequest(body, userHeaderKey) {
  const cfg = body || {};
  const provider = String(cfg.provider || process.env.API_PROVIDER || 'betsapi').toLowerCase();
  // Priorité à la variable d'environnement serveur (ne jamais exposer la clé dans le code public)
  const apiKey = String(process.env.API_KEY || userHeaderKey || '').trim();

  if (provider === 'betsapi') {
    return fetchBetsApi(apiKey, cfg.betsapiLeagueId || process.env.BETSAPI_LEAGUE_ID || '');
  }
  if (provider === 'apifootball') {
    return fetchApiFootball(
      apiKey,
      cfg.apiFootballLeagueId || process.env.APIFOOTBALL_LEAGUE_ID || '',
      cfg.apiFootballSeason || process.env.APIFOOTBALL_SEASON || ''
    );
  }
  if (provider === 'custom') {
    return fetchCustomProvider(
      apiKey,
      cfg.customUpcomingUrl || process.env.CUSTOM_UPCOMING_URL || '',
      cfg.customResultsUrl || process.env.CUSTOM_RESULTS_URL || '',
      cfg.customAuthHeader || process.env.CUSTOM_AUTH_HEADER || 'x-api-key'
    );
  }
  throw new Error(`Fournisseur inconnu : ${provider}`);
}

module.exports = { handleProxyRequest };
