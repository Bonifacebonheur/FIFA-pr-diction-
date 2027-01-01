/* FIFA VIRTUAL PREDICTOR PRO — Moteur statistique bi-Poisson (client & démo isolée) */
(function (global) {
  'use strict';

  const MAX_GOALS = 8;

  function factorial(n) {
    if (n <= 1) return 1;
    let res = 1;
    for (let i = 2; i <= n; i++) res *= i;
    return res;
  }

  function poissonPmf(lambda, k) {
    if (lambda <= 0) return k === 0 ? 1 : 0;
    return (Math.exp(-lambda) * Math.pow(lambda, k)) / factorial(k);
  }

  function roundPct(val) {
    return Math.round(val * 1000) / 10;
  }

  function roundTwo(val) {
    return Math.round(val * 100) / 100;
  }

  function buildTotalDistribution(lambda) {
    const raw = [];
    let sum = 0;
    for (let k = 0; k <= MAX_GOALS; k++) {
      const p = poissonPmf(lambda, k);
      raw.push(p);
      sum += p;
    }
    const norm = sum > 0 ? sum : 1;
    return raw.map((p) => p / norm);
  }

  function analyzeTeamPerformance(teamName, finishedMatches) {
    const matches = (finishedMatches || [])
      .filter((m) => m.status === 'FINISHED' && m.scoreFT && (m.homeTeam === teamName || m.awayTeam === teamName))
      .sort((a, b) => Number(b.kickoffMillis) - Number(a.kickoffMillis));

    const totalMatches = matches.length;
    if (totalMatches === 0) {
      return {
        teamName,
        totalMatches: 0,
        htMatchesCount: 0,
        wins: 0,
        draws: 0,
        losses: 0,
        winRate: 0,
        avgScoredFT: 0,
        avgConcededFT: 0,
        avgScored1H: null,
        avgConceded1H: null,
        avgScored2H: null,
        avgConceded2H: null,
        over15Rate: 0,
        over25Rate: 0,
        form: []
      };
    }

    let wins = 0;
    let draws = 0;
    let losses = 0;
    let scoredFT = 0;
    let concededFT = 0;
    let over15 = 0;
    let over25 = 0;
    let htMatchesCount = 0;
    let scored1H = 0;
    let conceded1H = 0;
    let scored2H = 0;
    let conceded2H = 0;
    const form = [];

    for (const m of matches) {
      const isHome = m.homeTeam === teamName;
      const gf = isHome ? m.scoreFT.home : m.scoreFT.away;
      const ga = isHome ? m.scoreFT.away : m.scoreFT.home;

      scoredFT += gf;
      concededFT += ga;
      if (gf + ga >= 2) over15++;
      if (gf + ga >= 3) over25++;

      if (gf > ga) {
        wins++;
        if (form.length < 6) form.push('V');
      } else if (gf === ga) {
        draws++;
        if (form.length < 6) form.push('N');
      } else {
        losses++;
        if (form.length < 6) form.push('D');
      }

      if (m.scoreHT && typeof m.scoreHT.home === 'number' && typeof m.scoreHT.away === 'number') {
        const gf1 = isHome ? m.scoreHT.home : m.scoreHT.away;
        const ga1 = isHome ? m.scoreHT.away : m.scoreHT.home;
        htMatchesCount++;
        scored1H += gf1;
        conceded1H += ga1;
        scored2H += Math.max(0, gf - gf1);
        conceded2H += Math.max(0, ga - ga1);
      }
    }

    return {
      teamName,
      totalMatches,
      htMatchesCount,
      wins,
      draws,
      losses,
      winRate: roundPct(wins / totalMatches),
      avgScoredFT: roundTwo(scoredFT / totalMatches),
      avgConcededFT: roundTwo(concededFT / totalMatches),
      avgScored1H: htMatchesCount > 0 ? roundTwo(scored1H / htMatchesCount) : null,
      avgConceded1H: htMatchesCount > 0 ? roundTwo(conceded1H / htMatchesCount) : null,
      avgScored2H: htMatchesCount > 0 ? roundTwo(scored2H / htMatchesCount) : null,
      avgConceded2H: htMatchesCount > 0 ? roundTwo(conceded2H / htMatchesCount) : null,
      over15Rate: roundPct(over15 / totalMatches),
      over25Rate: roundPct(over25 / totalMatches),
      form
    };
  }

  function generatePrediction(match, finishedMatches, minHistoryMatches = 5, isDemo = false) {
    const homeStats = analyzeTeamPerformance(match.homeTeam, finishedMatches);
    const awayStats = analyzeTeamPerformance(match.awayTeam, finishedMatches);

    if (homeStats.totalMatches < minHistoryMatches || awayStats.totalMatches < minHistoryMatches) {
      return {
        sufficientData: false,
        reason: `Données historiques insuffisantes (min. ${minHistoryMatches} matchs/équipe). Actuel : ${match.homeTeam} (${homeStats.totalMatches}), ${match.awayTeam} (${awayStats.totalMatches}).`,
        matchId: match.id,
        homeTeam: match.homeTeam,
        awayTeam: match.awayTeam,
        league: match.league,
        kickoffMillis: match.kickoffMillis,
        isDemo
      };
    }

    const hasHT = homeStats.htMatchesCount >= minHistoryMatches &&
      awayStats.htMatchesCount >= minHistoryMatches &&
      homeStats.avgScored1H !== null && awayStats.avgConceded1H !== null &&
      awayStats.avgScored1H !== null && homeStats.avgConceded1H !== null &&
      homeStats.avgScored2H !== null && awayStats.avgConceded2H !== null &&
      awayStats.avgScored2H !== null && homeStats.avgConceded2H !== null;

    let lambdaHomeFT;
    let lambdaAwayFT;
    let halfTimePrediction;
    let highestHalfPrediction;

    if (hasHT) {
      const lH1 = Math.max(0.05, (homeStats.avgScored1H + awayStats.avgConceded1H) / 2);
      const lA1 = Math.max(0.05, (awayStats.avgScored1H + homeStats.avgConceded1H) / 2);
      const lH2 = Math.max(0.05, (homeStats.avgScored2H + awayStats.avgConceded2H) / 2);
      const lA2 = Math.max(0.05, (awayStats.avgScored2H + homeStats.avgConceded2H) / 2);

      lambdaHomeFT = lH1 + lH2;
      lambdaAwayFT = lA1 + lA2;

      const total1HExp = lH1 + lA1;
      const total2HExp = lH2 + lA2;
      const dist1H = buildTotalDistribution(total1HExp);
      const dist2H = buildTotalDistribution(total2HExp);

      let p1Higher = 0;
      let p2Higher = 0;
      let pEqual = 0;
      for (let t1 = 0; t1 <= MAX_GOALS; t1++) {
        for (let t2 = 0; t2 <= MAX_GOALS; t2++) {
          const joint = dist1H[t1] * dist2H[t2];
          if (t1 > t2) p1Higher += joint;
          else if (t2 > t1) p2Higher += joint;
          else pEqual += joint;
        }
      }

      halfTimePrediction = {
        available: true,
        firstHalf: {
          expectedTotal: roundTwo(total1HExp),
          predictedTotal: Math.round(total1HExp),
          over05Prob: roundPct(Math.min(1, Math.max(0, 1 - dist1H[0]))),
          over15Prob: roundPct(Math.min(1, Math.max(0, 1 - dist1H[0] - dist1H[1])))
        },
        secondHalf: {
          expectedTotal: roundTwo(total2HExp),
          predictedTotal: Math.round(total2HExp),
          over05Prob: roundPct(Math.min(1, Math.max(0, 1 - dist2H[0]))),
          over15Prob: roundPct(Math.min(1, Math.max(0, 1 - dist2H[0] - dist2H[1])))
        }
      };

      let predicted = 'SECOND_HALF';
      if (p1Higher >= p2Higher && p1Higher >= pEqual) predicted = 'FIRST_HALF';
      else if (pEqual >= p1Higher && pEqual >= p2Higher) predicted = 'EQUAL';

      highestHalfPrediction = {
        available: true,
        predicted,
        probabilities: {
          firstHalf: roundPct(p1Higher),
          secondHalf: roundPct(p2Higher),
          equal: roundPct(pEqual)
        }
      };
    } else {
      lambdaHomeFT = Math.max(0.1, (homeStats.avgScoredFT + awayStats.avgConcededFT) / 2);
      lambdaAwayFT = Math.max(0.1, (awayStats.avgScoredFT + homeStats.avgConcededFT) / 2);
      const reason = 'Scores de mi-temps insuffisants dans les données API.';
      halfTimePrediction = { available: false, reason };
      highestHalfPrediction = { available: false, reason };
    }

    let pHome = 0;
    let pDraw = 0;
    let pAway = 0;
    let pU15 = 0;
    let pU25 = 0;
    let mass = 0;
    const scoreRows = [];

    for (let h = 0; h <= MAX_GOALS; h++) {
      const ph = poissonPmf(lambdaHomeFT, h);
      for (let a = 0; a <= MAX_GOALS; a++) {
        const pa = poissonPmf(lambdaAwayFT, a);
        const p = ph * pa;
        mass += p;
        scoreRows.push({ score: `${h}-${a}`, prob: p });
        if (h > a) pHome += p;
        else if (h === a) pDraw += p;
        else pAway += p;
        if (h + a <= 1) pU15 += p;
        if (h + a <= 2) pU25 += p;
      }
    }

    const norm = mass > 0 ? mass : 1;
    pHome /= norm;
    pDraw /= norm;
    pAway /= norm;
    pU15 /= norm;
    pU25 /= norm;

    const topScores = scoreRows
      .sort((a, b) => b.prob - a.prob)
      .slice(0, 5)
      .map((s) => ({ score: s.score, probability: roundPct(s.prob / norm) }));

    let predicted1X2 = 'DRAW';
    if (pHome >= pDraw && pHome >= pAway) predicted1X2 = 'HOME';
    else if (pAway >= pDraw && pAway >= pHome) predicted1X2 = 'AWAY';

    const over15 = Math.min(1, Math.max(0, 1 - pU15));
    const over25 = Math.min(1, Math.max(0, 1 - pU25));

    return {
      sufficientData: true,
      matchId: match.id,
      homeTeam: match.homeTeam,
      awayTeam: match.awayTeam,
      league: match.league,
      kickoffMillis: match.kickoffMillis,
      isDemo,
      isSettled: false,
      createdAtMillis: Date.now(),
      sampleSizes: {
        homeMatches: homeStats.totalMatches,
        awayMatches: awayStats.totalMatches,
        homeHTMatches: homeStats.htMatchesCount,
        awayHTMatches: awayStats.htMatchesCount
      },
      expectedGoalsFT: {
        home: roundTwo(lambdaHomeFT),
        away: roundTwo(lambdaAwayFT),
        total: roundTwo(lambdaHomeFT + lambdaAwayFT)
      },
      probabilities1X2: {
        home: roundPct(pHome),
        draw: roundPct(pDraw),
        away: roundPct(pAway)
      },
      predicted1X2,
      goalsMarket: {
        over15Prob: roundPct(over15),
        over25Prob: roundPct(over25),
        under25Prob: roundPct(pU25),
        predictedOver15: over15 >= 0.5,
        predictedOver25: over25 >= 0.5,
        predictedUnder25: pU25 > 0.5
      },
      exactScore: {
        predicted: topScores[0].score,
        probability: topScores[0].probability,
        topScores
      },
      halfTimePrediction,
      highestHalfPrediction
    };
  }

  function settleSinglePrediction(pred, finishedMatch) {
    if (!pred || pred.isSettled || !pred.sufficientData) return null;
    if (!finishedMatch || finishedMatch.status !== 'FINISHED' || !finishedMatch.scoreFT) return null;

    const ft = finishedMatch.scoreFT;
    const totalFT = ft.home + ft.away;
    const actualOutcome = ft.home > ft.away ? 'HOME' : ft.home === ft.away ? 'DRAW' : 'AWAY';
    const actualScore = `${ft.home}-${ft.away}`;

    let scoreHT = null;
    let total1H = null;
    let total2H = null;
    let highestHalf = null;

    if (finishedMatch.scoreHT && typeof finishedMatch.scoreHT.home === 'number') {
      const ht = finishedMatch.scoreHT;
      scoreHT = `${ht.home}-${ht.away}`;
      total1H = ht.home + ht.away;
      total2H = totalFT - total1H;
      highestHalf = total1H > total2H ? 'FIRST_HALF' : total2H > total1H ? 'SECOND_HALF' : 'EQUAL';
    }

    return {
      ...pred,
      isSettled: true,
      settledAtMillis: Date.now(),
      actualResult: { scoreFT: actualScore, scoreHT, totalFT, total1H, total2H, outcome1X2: actualOutcome, highestHalf },
      evaluation: {
        correct1X2: pred.predicted1X2 === actualOutcome,
        correctOver15: pred.goalsMarket.predictedOver15 === (totalFT >= 2),
        correctOver25: pred.goalsMarket.predictedOver25 === (totalFT >= 3),
        correctUnder25: pred.goalsMarket.predictedUnder25 === (totalFT <= 2),
        correctExactScore: pred.exactScore.predicted === actualScore,
        correctHighestHalf: (pred.highestHalfPrediction?.available && highestHalf)
          ? pred.highestHalfPrediction.predicted === highestHalf
          : null,
        correct1HTotal: (pred.halfTimePrediction?.available && total1H !== null)
          ? pred.halfTimePrediction.firstHalf.predictedTotal === total1H
          : null,
        correct2HTotal: (pred.halfTimePrediction?.available && total2H !== null)
          ? pred.halfTimePrediction.secondHalf.predictedTotal === total2H
          : null
      }
    };
  }

  function computeDashboardMetrics(predictions) {
    const list = predictions || [];
    const settled = list.filter((p) => p.isSettled && p.evaluation);

    function rate(key) {
      const valid = settled.filter((p) => typeof p.evaluation[key] === 'boolean');
      if (valid.length === 0) return { rate: null, hits: 0, total: 0 };
      const hits = valid.filter((p) => p.evaluation[key]).length;
      return { rate: roundPct(hits / valid.length), hits, total: valid.length };
    }

    const chronological = [...settled].sort((a, b) => (a.createdAtMillis || 0) - (b.createdAtMillis || 0));
    let cumHits = 0;
    const timeline = chronological.map((p, idx) => {
      if (p.evaluation.correct1X2) cumHits++;
      return {
        label: `#${idx + 1} ${String(p.homeTeam).split(' (')[0].slice(0, 8)}-${String(p.awayTeam).split(' (')[0].slice(0, 8)}`,
        accuracy1X2: roundPct(cumHits / (idx + 1))
      };
    });

    return {
      totalPredictions: list.length,
      pendingPredictions: list.length - settled.length,
      settledPredictions: settled.length,
      outcome1X2: rate('correct1X2'),
      over15: rate('correctOver15'),
      over25: rate('correctOver25'),
      under25: rate('correctUnder25'),
      exactScore: rate('correctExactScore'),
      highestHalf: rate('correctHighestHalf'),
      firstHalfTotal: rate('correct1HTotal'),
      secondHalfTotal: rate('correct2HTotal'),
      timeline
    };
  }

  function buildDemoDataset() {
    const now = Date.now();
    const min = 60000;
    const hr = 60 * min;

    const finished = [
      { id: 'demo_f1', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 14 * hr, status: 'FINISHED', homeTeam: 'Real Madrid (Vortex)', awayTeam: 'Man City (Kira)', scoreFT: { home: 3, away: 1 }, scoreHT: { home: 2, away: 0 } },
      { id: 'demo_f2', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 12 * hr, status: 'FINISHED', homeTeam: 'Bayern (Nova)', awayTeam: 'Real Madrid (Vortex)', scoreFT: { home: 2, away: 2 }, scoreHT: { home: 1, away: 1 } },
      { id: 'demo_f3', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 10 * hr, status: 'FINISHED', homeTeam: 'Real Madrid (Vortex)', awayTeam: 'PSG (Luno)', scoreFT: { home: 2, away: 1 }, scoreHT: { home: 0, away: 1 } },
      { id: 'demo_f4', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 8 * hr, status: 'FINISHED', homeTeam: 'Liverpool (Zed)', awayTeam: 'Real Madrid (Vortex)', scoreFT: { home: 1, away: 3 }, scoreHT: { home: 1, away: 1 } },
      { id: 'demo_f5', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 6 * hr, status: 'FINISHED', homeTeam: 'Real Madrid (Vortex)', awayTeam: 'Arsenal (Milo)', scoreFT: { home: 4, away: 2 }, scoreHT: { home: 1, away: 1 } },
      { id: 'demo_f6', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 4 * hr, status: 'FINISHED', homeTeam: 'Real Madrid (Vortex)', awayTeam: 'Barcelona (Soren)', scoreFT: { home: 1, away: 0 }, scoreHT: { home: 0, away: 0 } },

      { id: 'demo_f7', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 13 * hr, status: 'FINISHED', homeTeam: 'Man City (Kira)', awayTeam: 'PSG (Luno)', scoreFT: { home: 3, away: 2 }, scoreHT: { home: 1, away: 1 } },
      { id: 'demo_f8', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 11 * hr, status: 'FINISHED', homeTeam: 'Arsenal (Milo)', awayTeam: 'Man City (Kira)', scoreFT: { home: 1, away: 2 }, scoreHT: { home: 0, away: 1 } },
      { id: 'demo_f9', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 9 * hr, status: 'FINISHED', homeTeam: 'Man City (Kira)', awayTeam: 'Liverpool (Zed)', scoreFT: { home: 2, away: 2 }, scoreHT: { home: 0, away: 1 } },
      { id: 'demo_f10', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 7 * hr, status: 'FINISHED', homeTeam: 'Barcelona (Soren)', awayTeam: 'Man City (Kira)', scoreFT: { home: 2, away: 3 }, scoreHT: { home: 1, away: 1 } },

      { id: 'demo_f11', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 11 * hr, status: 'FINISHED', homeTeam: 'Bayern (Nova)', awayTeam: 'Liverpool (Zed)', scoreFT: { home: 1, away: 1 }, scoreHT: { home: 0, away: 0 } },
      { id: 'demo_f12', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 9 * hr, status: 'FINISHED', homeTeam: 'PSG (Luno)', awayTeam: 'Bayern (Nova)', scoreFT: { home: 2, away: 3 }, scoreHT: { home: 1, away: 1 } },
      { id: 'demo_f13', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 7 * hr, status: 'FINISHED', homeTeam: 'Bayern (Nova)', awayTeam: 'Arsenal (Milo)', scoreFT: { home: 2, away: 0 }, scoreHT: { home: 1, away: 0 } },
      { id: 'demo_f14', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 5 * hr, status: 'FINISHED', homeTeam: 'Barcelona (Soren)', awayTeam: 'Bayern (Nova)', scoreFT: { home: 1, away: 2 }, scoreHT: { home: 0, away: 1 } },

      { id: 'demo_f15', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 5 * hr, status: 'FINISHED', homeTeam: 'PSG (Luno)', awayTeam: 'Arsenal (Milo)', scoreFT: { home: 3, away: 1 }, scoreHT: { home: 1, away: 0 } },
      { id: 'demo_f16', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 4 * hr, status: 'FINISHED', homeTeam: 'Liverpool (Zed)', awayTeam: 'Barcelona (Soren)', scoreFT: { home: 2, away: 2 }, scoreHT: { home: 1, away: 1 } },
      { id: 'demo_f17', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 3 * hr, status: 'FINISHED', homeTeam: 'PSG (Luno)', awayTeam: 'Liverpool (Zed)', scoreFT: { home: 1, away: 2 }, scoreHT: { home: 0, away: 1 } },
      { id: 'demo_f18', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 2 * hr, status: 'FINISHED', homeTeam: 'Bayern (Nova)', awayTeam: 'Barcelona (Soren)', scoreFT: { home: 3, away: 1 }, scoreHT: { home: 1, away: 0 } },
      { id: 'demo_f19', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 1 * hr, status: 'FINISHED', homeTeam: 'Man City (Kira)', awayTeam: 'Bayern (Nova)', scoreFT: { home: 2, away: 1 }, scoreHT: { home: 1, away: 1 } },

      { id: 'demo_f20', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 90 * min, status: 'FINISHED', homeTeam: 'Inter (Rookie)', awayTeam: 'Arsenal (Milo)', scoreFT: { home: 0, away: 2 }, scoreHT: { home: 0, away: 1 } },

      { id: 'demo_s1', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 50 * min, status: 'FINISHED', homeTeam: 'Real Madrid (Vortex)', awayTeam: 'Bayern (Nova)', scoreFT: { home: 3, away: 1 }, scoreHT: { home: 1, away: 0 } },
      { id: 'demo_s2', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 40 * min, status: 'FINISHED', homeTeam: 'Man City (Kira)', awayTeam: 'Arsenal (Milo)', scoreFT: { home: 2, away: 0 }, scoreHT: { home: 1, away: 0 } },
      { id: 'demo_s3', league: 'Esoccer Battle - 8 mins', kickoffMillis: now - 30 * min, status: 'FINISHED', homeTeam: 'PSG (Luno)', awayTeam: 'Barcelona (Soren)', scoreFT: { home: 2, away: 2 }, scoreHT: { home: 0, away: 2 } }
    ];

    const upcoming = [
      { id: 'demo_u1', league: 'Esoccer Battle - 8 mins', kickoffMillis: now + 12 * min, status: 'UPCOMING', homeTeam: 'Real Madrid (Vortex)', awayTeam: 'Man City (Kira)' },
      { id: 'demo_u2', league: 'Esoccer Battle - 8 mins', kickoffMillis: now + 24 * min, status: 'UPCOMING', homeTeam: 'Bayern (Nova)', awayTeam: 'PSG (Luno)' },
      { id: 'demo_u3', league: 'Esoccer Battle - 8 mins', kickoffMillis: now + 36 * min, status: 'UPCOMING', homeTeam: 'Liverpool (Zed)', awayTeam: 'Real Madrid (Vortex)' },
      { id: 'demo_u4', league: 'Esoccer Battle - 8 mins', kickoffMillis: now + 48 * min, status: 'UPCOMING', homeTeam: 'Barcelona (Soren)', awayTeam: 'Bayern (Nova)' },
      { id: 'demo_u5', league: 'Esoccer Battle - 8 mins', kickoffMillis: now + 60 * min, status: 'UPCOMING', homeTeam: 'Inter (Rookie)', awayTeam: 'Man City (Kira)' }
    ];

    return { upcoming, finished };
  }

  global.FvpEngine = {
    analyzeTeamPerformance,
    generatePrediction,
    settleSinglePrediction,
    computeDashboardMetrics,
    buildDemoDataset
  };
})(window);
