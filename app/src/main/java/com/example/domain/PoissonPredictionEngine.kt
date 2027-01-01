package com.example.domain

import com.example.data.model.ActualResult
import com.example.data.model.DashboardMetrics
import com.example.data.model.ExactScorePrediction
import com.example.data.model.ExpectedGoalsFT
import com.example.data.model.GoalsMarketPrediction
import com.example.data.model.HalfTimePrediction
import com.example.data.model.HalfTotalBreakdown
import com.example.data.model.HalfWinner
import com.example.data.model.HighestHalfPrediction
import com.example.data.model.HighestHalfProbabilities
import com.example.data.model.MarketMetric
import com.example.data.model.MatchItem
import com.example.data.model.MatchPrediction
import com.example.data.model.MatchStatus
import com.example.data.model.PredictionEvaluation
import com.example.data.model.PredictionOutcome
import com.example.data.model.Probabilities1X2
import com.example.data.model.SampleSizes
import com.example.data.model.TeamStats
import com.example.data.model.TimelinePoint
import com.example.data.model.TopScore
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object PoissonPredictionEngine {

    private const val MAX_GOALS = 8

    private fun factorial(n: Int): Double {
        if (n <= 1) return 1.0
        var res = 1.0
        for (i in 2..n) res *= i
        return res
    }

    private fun poissonPmf(lambda: Double, k: Int): Double {
        if (lambda <= 0.0) return if (k == 0) 1.0 else 0.0
        return (exp(-lambda) * lambda.pow(k)) / factorial(k)
    }

    private fun roundPct(value: Double): Double = (value * 1000.0).roundToLong() / 10.0

    private fun roundTwo(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    private fun buildTotalDistribution(lambda: Double): DoubleArray {
        val raw = DoubleArray(MAX_GOALS + 1) { k -> poissonPmf(lambda, k) }
        val sum = raw.sum().takeIf { it > 0.0 } ?: 1.0
        return DoubleArray(MAX_GOALS + 1) { k -> raw[k] / sum }
    }

    /**
     * Analyse les performances historiques réelles d'une équipe depuis les matchs terminés uniquement.
     */
    fun analyzeTeamPerformance(teamName: String, finishedMatches: List<MatchItem>): TeamStats {
        val matches = finishedMatches
            .filter {
                it.status == MatchStatus.FINISHED &&
                    it.scoreFT != null &&
                    (it.homeTeam == teamName || it.awayTeam == teamName)
            }
            .sortedByDescending { it.kickoffMillis }

        val totalMatches = matches.size
        if (totalMatches == 0) {
            return TeamStats(
                teamName = teamName,
                totalMatches = 0,
                htMatchesCount = 0,
                wins = 0,
                draws = 0,
                losses = 0,
                winRate = 0.0,
                avgScoredFT = 0.0,
                avgConcededFT = 0.0,
                avgScored1H = null,
                avgConceded1H = null,
                avgScored2H = null,
                avgConceded2H = null,
                over15Rate = 0.0,
                over25Rate = 0.0,
                form = emptyList(),
                recentMatches = emptyList()
            )
        }

        var wins = 0
        var draws = 0
        var losses = 0
        var scoredFT = 0
        var concededFT = 0
        var over15 = 0
        var over25 = 0

        var htMatchesCount = 0
        var scored1H = 0
        var conceded1H = 0
        var scored2H = 0
        var conceded2H = 0
        val form = mutableListOf<String>()

        for (m in matches) {
            val ft = m.scoreFT ?: continue
            val isHome = m.homeTeam == teamName
            val gf = if (isHome) ft.home else ft.away
            val ga = if (isHome) ft.away else ft.home

            scoredFT += gf
            concededFT += ga
            if (gf + ga >= 2) over15++
            if (gf + ga >= 3) over25++

            when {
                gf > ga -> {
                    wins++
                    if (form.size < 6) form.add("V")
                }
                gf == ga -> {
                    draws++
                    if (form.size < 6) form.add("N")
                }
                else -> {
                    losses++
                    if (form.size < 6) form.add("D")
                }
            }

            val ht = m.scoreHT
            if (ht != null) {
                val gf1 = if (isHome) ht.home else ht.away
                val ga1 = if (isHome) ht.away else ht.home
                val gf2 = max(0, gf - gf1)
                val ga2 = max(0, ga - ga1)
                htMatchesCount++
                scored1H += gf1
                conceded1H += ga1
                scored2H += gf2
                conceded2H += ga2
            }
        }

        return TeamStats(
            teamName = teamName,
            totalMatches = totalMatches,
            htMatchesCount = htMatchesCount,
            wins = wins,
            draws = draws,
            losses = losses,
            winRate = roundPct(wins.toDouble() / totalMatches),
            avgScoredFT = roundTwo(scoredFT.toDouble() / totalMatches),
            avgConcededFT = roundTwo(concededFT.toDouble() / totalMatches),
            avgScored1H = if (htMatchesCount > 0) roundTwo(scored1H.toDouble() / htMatchesCount) else null,
            avgConceded1H = if (htMatchesCount > 0) roundTwo(conceded1H.toDouble() / htMatchesCount) else null,
            avgScored2H = if (htMatchesCount > 0) roundTwo(scored2H.toDouble() / htMatchesCount) else null,
            avgConceded2H = if (htMatchesCount > 0) roundTwo(conceded2H.toDouble() / htMatchesCount) else null,
            over15Rate = roundPct(over15.toDouble() / totalMatches),
            over25Rate = roundPct(over25.toDouble() / totalMatches),
            form = form,
            recentMatches = matches.take(8)
        )
    }

    /**
     * Génère la prédiction bi-Poisson complète pour un match.
     * Refuse catégoriquement si l'une des deux équipes n'atteint pas minHistoryMatches.
     */
    fun generatePrediction(
        match: MatchItem,
        finishedMatches: List<MatchItem>,
        minHistoryMatches: Int = 5,
        isDemo: Boolean = false
    ): MatchPrediction {
        val homeStats = analyzeTeamPerformance(match.homeTeam, finishedMatches)
        val awayStats = analyzeTeamPerformance(match.awayTeam, finishedMatches)

        if (homeStats.totalMatches < minHistoryMatches || awayStats.totalMatches < minHistoryMatches) {
            return MatchPrediction(
                sufficientData = false,
                reason = "Données historiques insuffisantes (min. $minHistoryMatches matchs/équipe). Actuel : ${match.homeTeam} (${homeStats.totalMatches}), ${match.awayTeam} (${awayStats.totalMatches}).",
                matchId = match.id,
                homeTeam = match.homeTeam,
                awayTeam = match.awayTeam,
                league = match.league,
                kickoffMillis = match.kickoffMillis,
                isDemo = isDemo,
                sampleSizes = SampleSizes(
                    homeMatches = homeStats.totalMatches,
                    awayMatches = awayStats.totalMatches,
                    homeHTMatches = homeStats.htMatchesCount,
                    awayHTMatches = awayStats.htMatchesCount
                )
            )
        }

        val hasHalfTimeData = homeStats.htMatchesCount >= minHistoryMatches &&
            awayStats.htMatchesCount >= minHistoryMatches &&
            homeStats.avgScored1H != null && awayStats.avgConceded1H != null &&
            awayStats.avgScored1H != null && homeStats.avgConceded1H != null &&
            homeStats.avgScored2H != null && awayStats.avgConceded2H != null &&
            awayStats.avgScored2H != null && homeStats.avgConceded2H != null

        val lambdaHomeFT: Double
        val lambdaAwayFT: Double
        val halfTimePrediction: HalfTimePrediction
        val highestHalfPrediction: HighestHalfPrediction

        if (hasHalfTimeData) {
            val lH1 = max(0.05, (homeStats.avgScored1H!! + awayStats.avgConceded1H!!) / 2.0)
            val lA1 = max(0.05, (awayStats.avgScored1H!! + homeStats.avgConceded1H!!) / 2.0)
            val lH2 = max(0.05, (homeStats.avgScored2H!! + awayStats.avgConceded2H!!) / 2.0)
            val lA2 = max(0.05, (awayStats.avgScored2H!! + homeStats.avgConceded2H!!) / 2.0)

            lambdaHomeFT = lH1 + lH2
            lambdaAwayFT = lA1 + lA2

            val total1HExp = lH1 + lA1
            val total2HExp = lH2 + lA2
            val dist1H = buildTotalDistribution(total1HExp)
            val dist2H = buildTotalDistribution(total2HExp)

            var p1Higher = 0.0
            var p2Higher = 0.0
            var pEqual = 0.0
            for (t1 in 0..MAX_GOALS) {
                for (t2 in 0..MAX_GOALS) {
                    val joint = dist1H[t1] * dist2H[t2]
                    when {
                        t1 > t2 -> p1Higher += joint
                        t2 > t1 -> p2Higher += joint
                        else -> pEqual += joint
                    }
                }
            }

            val mostLikely1H = dist1H.indices.maxByOrNull { dist1H[it] } ?: 0
            val mostLikely2H = dist2H.indices.maxByOrNull { dist2H[it] } ?: 0

            halfTimePrediction = HalfTimePrediction(
                available = true,
                firstHalf = HalfTotalBreakdown(
                    expectedTotal = roundTwo(total1HExp),
                    predictedTotal = total1HExp.roundToInt(),
                    mostLikelyExactTotal = mostLikely1H,
                    over05Prob = roundPct((1.0 - dist1H[0]).coerceIn(0.0, 1.0)),
                    over15Prob = roundPct((1.0 - dist1H[0] - dist1H[1]).coerceIn(0.0, 1.0))
                ),
                secondHalf = HalfTotalBreakdown(
                    expectedTotal = roundTwo(total2HExp),
                    predictedTotal = total2HExp.roundToInt(),
                    mostLikelyExactTotal = mostLikely2H,
                    over05Prob = roundPct((1.0 - dist2H[0]).coerceIn(0.0, 1.0)),
                    over15Prob = roundPct((1.0 - dist2H[0] - dist2H[1]).coerceIn(0.0, 1.0))
                )
            )

            val halfWinner = when {
                p1Higher >= p2Higher && p1Higher >= pEqual -> HalfWinner.FIRST_HALF
                pEqual >= p1Higher && pEqual >= p2Higher -> HalfWinner.EQUAL
                else -> HalfWinner.SECOND_HALF
            }

            highestHalfPrediction = HighestHalfPrediction(
                available = true,
                predicted = halfWinner,
                probabilities = HighestHalfProbabilities(
                    firstHalf = roundPct(p1Higher),
                    secondHalf = roundPct(p2Higher),
                    equal = roundPct(pEqual)
                )
            )
        } else {
            lambdaHomeFT = max(0.1, (homeStats.avgScoredFT + awayStats.avgConcededFT) / 2.0)
            lambdaAwayFT = max(0.1, (awayStats.avgScoredFT + homeStats.avgConcededFT) / 2.0)
            val missingReason = "Scores de mi-temps insuffisants dans les données API."
            halfTimePrediction = HalfTimePrediction(available = false, reason = missingReason)
            highestHalfPrediction = HighestHalfPrediction(available = false, reason = missingReason)
        }

        // Matrice Poisson Temps Réglementaire
        var pHomeWin = 0.0
        var pDraw = 0.0
        var pAwayWin = 0.0
        var pUnder15 = 0.0
        var pUnder25 = 0.0
        var totalMass = 0.0

        data class RawScore(val label: String, val prob: Double)
        val rawScores = ArrayList<RawScore>((MAX_GOALS + 1) * (MAX_GOALS + 1))

        for (h in 0..MAX_GOALS) {
            val ph = poissonPmf(lambdaHomeFT, h)
            for (a in 0..MAX_GOALS) {
                val pa = poissonPmf(lambdaAwayFT, a)
                val p = ph * pa
                totalMass += p
                rawScores.add(RawScore("$h-$a", p))

                when {
                    h > a -> pHomeWin += p
                    h == a -> pDraw += p
                    else -> pAwayWin += p
                }
                if (h + a <= 1) pUnder15 += p
                if (h + a <= 2) pUnder25 += p
            }
        }

        val norm = totalMass.takeIf { it > 0.0 } ?: 1.0
        pHomeWin /= norm
        pDraw /= norm
        pAwayWin /= norm
        pUnder15 /= norm
        pUnder25 /= norm

        val topScores = rawScores
            .sortedByDescending { it.prob }
            .take(5)
            .map { TopScore(it.label, roundPct(it.prob / norm)) }

        val predictedOutcome = when {
            pHomeWin >= pDraw && pHomeWin >= pAwayWin -> PredictionOutcome.HOME
            pAwayWin >= pDraw && pAwayWin >= pHomeWin -> PredictionOutcome.AWAY
            else -> PredictionOutcome.DRAW
        }

        val over15Prob = (1.0 - pUnder15).coerceIn(0.0, 1.0)
        val over25Prob = (1.0 - pUnder25).coerceIn(0.0, 1.0)

        return MatchPrediction(
            sufficientData = true,
            matchId = match.id,
            homeTeam = match.homeTeam,
            awayTeam = match.awayTeam,
            league = match.league,
            kickoffMillis = match.kickoffMillis,
            isDemo = isDemo,
            sampleSizes = SampleSizes(
                homeMatches = homeStats.totalMatches,
                awayMatches = awayStats.totalMatches,
                homeHTMatches = homeStats.htMatchesCount,
                awayHTMatches = awayStats.htMatchesCount
            ),
            expectedGoalsFT = ExpectedGoalsFT(
                home = roundTwo(lambdaHomeFT),
                away = roundTwo(lambdaAwayFT),
                total = roundTwo(lambdaHomeFT + lambdaAwayFT)
            ),
            probabilities1X2 = Probabilities1X2(
                home = roundPct(pHomeWin),
                draw = roundPct(pDraw),
                away = roundPct(pAwayWin)
            ),
            predicted1X2 = predictedOutcome,
            goalsMarket = GoalsMarketPrediction(
                over15Prob = roundPct(over15Prob),
                over25Prob = roundPct(over25Prob),
                under25Prob = roundPct(pUnder25),
                predictedOver15 = over15Prob >= 0.5,
                predictedOver25 = over25Prob >= 0.5,
                predictedUnder25 = pUnder25 > 0.5
            ),
            exactScore = ExactScorePrediction(
                predicted = topScores.first().score,
                probability = topScores.first().probability,
                topScores = topScores
            ),
            halfTimePrediction = halfTimePrediction,
            highestHalfPrediction = highestHalfPrediction
        )
    }

    /**
     * Réconcilie une prédiction en attente avec le résultat final réel.
     */
    fun settleSinglePrediction(pred: MatchPrediction, finishedMatch: MatchItem): MatchPrediction? {
        if (pred.isSettled || !pred.sufficientData) return null
        if (finishedMatch.status != MatchStatus.FINISHED) return null
        val ft = finishedMatch.scoreFT ?: return null
        val goalsMarket = pred.goalsMarket ?: return null
        val exactScore = pred.exactScore ?: return null
        val predicted1X2 = pred.predicted1X2 ?: return null

        val totalFT = ft.total
        val actualOutcome = when {
            ft.home > ft.away -> PredictionOutcome.HOME
            ft.home == ft.away -> PredictionOutcome.DRAW
            else -> PredictionOutcome.AWAY
        }

        val ht = finishedMatch.scoreHT
        val actualHTStr = ht?.formatted()
        val actualTotal1H = ht?.total
        val actualTotal2H = if (actualTotal1H != null) totalFT - actualTotal1H else null
        val actualHighestHalf = if (actualTotal1H != null && actualTotal2H != null) {
            when {
                actualTotal1H > actualTotal2H -> HalfWinner.FIRST_HALF
                actualTotal2H > actualTotal1H -> HalfWinner.SECOND_HALF
                else -> HalfWinner.EQUAL
            }
        } else null

        val eval = PredictionEvaluation(
            correct1X2 = predicted1X2 == actualOutcome,
            correctOver15 = goalsMarket.predictedOver15 == (totalFT >= 2),
            correctOver25 = goalsMarket.predictedOver25 == (totalFT >= 3),
            correctUnder25 = goalsMarket.predictedUnder25 == (totalFT <= 2),
            correctExactScore = exactScore.predicted == ft.formatted(),
            correctHighestHalf = if (pred.highestHalfPrediction?.available == true && actualHighestHalf != null) {
                pred.highestHalfPrediction.predicted == actualHighestHalf
            } else null,
            correct1HTotal = if (pred.halfTimePrediction?.available == true && actualTotal1H != null) {
                pred.halfTimePrediction.firstHalf?.predictedTotal == actualTotal1H
            } else null,
            correct2HTotal = if (pred.halfTimePrediction?.available == true && actualTotal2H != null) {
                pred.halfTimePrediction.secondHalf?.predictedTotal == actualTotal2H
            } else null
        )

        return pred.copy(
            isSettled = true,
            settledAtMillis = System.currentTimeMillis(),
            actualResult = ActualResult(
                scoreFT = ft.formatted(),
                scoreHT = actualHTStr,
                totalFT = totalFT,
                total1H = actualTotal1H,
                total2H = actualTotal2H,
                outcome1X2 = actualOutcome,
                highestHalf = actualHighestHalf
            ),
            evaluation = eval
        )
    }

    /**
     * Calcule les indicateurs réels du tableau de bord à partir des prédictions vérifiées.
     */
    fun computeDashboardMetrics(predictions: List<MatchPrediction>): DashboardMetrics {
        val settled = predictions.filter { it.isSettled && it.evaluation != null }
        val total = predictions.size
        val settledCount = settled.size

        fun rate(selector: (PredictionEvaluation) -> Boolean?): MarketMetric {
            val valid = settled.mapNotNull { it.evaluation?.let(selector) }
            if (valid.isEmpty()) return MarketMetric(null, 0, 0)
            val hits = valid.count { it }
            return MarketMetric(roundPct(hits.toDouble() / valid.size), hits, valid.size)
        }

        val chronological = settled.sortedBy { it.createdAtMillis }
        var cumHits = 0
        val timeline = chronological.mapIndexed { idx, p ->
            if (p.evaluation?.correct1X2 == true) cumHits++
            val homeShort = p.homeTeam.substringBefore(" (").take(10)
            val awayShort = p.awayTeam.substringBefore(" (").take(10)
            TimelinePoint(
                label = "#${idx + 1} $homeShort-$awayShort",
                accuracy1X2 = roundPct(cumHits.toDouble() / (idx + 1))
            )
        }

        return DashboardMetrics(
            totalPredictions = total,
            pendingPredictions = total - settledCount,
            settledPredictions = settledCount,
            outcome1X2 = rate { it.correct1X2 },
            over15 = rate { it.correctOver15 },
            over25 = rate { it.correctOver25 },
            under25 = rate { it.correctUnder25 },
            exactScore = rate { it.correctExactScore },
            highestHalf = rate { it.correctHighestHalf },
            firstHalfTotal = rate { it.correct1HTotal },
            secondHalfTotal = rate { it.correct2HTotal },
            timeline = timeline
        )
    }
}
