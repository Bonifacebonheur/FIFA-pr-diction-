package com.example.data.local

import androidx.room.Entity
import com.example.data.model.ActualResult
import com.example.data.model.ExactScorePrediction
import com.example.data.model.ExpectedGoalsFT
import com.example.data.model.GoalsMarketPrediction
import com.example.data.model.HalfTimePrediction
import com.example.data.model.HalfTotalBreakdown
import com.example.data.model.HalfWinner
import com.example.data.model.HighestHalfPrediction
import com.example.data.model.HighestHalfProbabilities
import com.example.data.model.MatchPrediction
import com.example.data.model.PredictionEvaluation
import com.example.data.model.PredictionOutcome
import com.example.data.model.Probabilities1X2
import com.example.data.model.SampleSizes
import com.example.data.model.TopScore
import org.json.JSONArray
import org.json.JSONObject

@Entity(
    tableName = "predictions",
    primaryKeys = ["matchId", "isDemo"]
)
data class PredictionEntity(
    val matchId: String,
    val isDemo: Boolean,
    val homeTeam: String,
    val awayTeam: String,
    val league: String,
    val kickoffMillis: Long,
    val isSettled: Boolean,
    val createdAtMillis: Long,
    val settledAtMillis: Long?,
    // Sample sizes
    val homeMatches: Int,
    val awayMatches: Int,
    val homeHTMatches: Int,
    val awayHTMatches: Int,
    // Expected FT
    val xgHome: Double,
    val xgAway: Double,
    val xgTotal: Double,
    // 1X2
    val probHome: Double,
    val probDraw: Double,
    val probAway: Double,
    val predicted1X2: String,
    // Goals market
    val over15Prob: Double,
    val over25Prob: Double,
    val under25Prob: Double,
    val predictedOver15: Boolean,
    val predictedOver25: Boolean,
    val predictedUnder25: Boolean,
    // Exact score
    val exactScorePredicted: String,
    val exactScoreProb: Double,
    val topScoresJson: String,
    // Half-time
    val htAvailable: Boolean,
    val htReason: String?,
    val ht1HExp: Double?,
    val ht1HPred: Int?,
    val ht1HExact: Int?,
    val ht1HO05: Double?,
    val ht1HO15: Double?,
    val ht2HExp: Double?,
    val ht2HPred: Int?,
    val ht2HExact: Int?,
    val ht2HO05: Double?,
    val ht2HO15: Double?,
    // Highest scoring half
    val highestHalfAvailable: Boolean,
    val highestHalfPred: String?,
    val highestHalf1HProb: Double?,
    val highestHalf2HProb: Double?,
    val highestHalfEqProb: Double?,
    // Actual result (settled)
    val actualScoreFT: String?,
    val actualScoreHT: String?,
    val actualTotalFT: Int?,
    val actualTotal1H: Int?,
    val actualTotal2H: Int?,
    val actualOutcome1X2: String?,
    val actualHighestHalf: String?,
    // Evaluation flags
    val eval1X2: Boolean?,
    val evalOver15: Boolean?,
    val evalOver25: Boolean?,
    val evalUnder25: Boolean?,
    val evalExactScore: Boolean?,
    val evalHighestHalf: Boolean?,
    val eval1HTotal: Boolean?,
    val eval2HTotal: Boolean?
) {
    fun toDomain(): MatchPrediction {
        val topScores = buildList {
            try {
                val arr = JSONArray(topScoresJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(TopScore(obj.optString("score"), obj.optDouble("prob")))
                }
            } catch (_: Exception) {
                // fallback empty
            }
        }

        val htPred = if (htAvailable && ht1HExp != null && ht1HPred != null && ht2HExp != null && ht2HPred != null) {
            HalfTimePrediction(
                available = true,
                firstHalf = HalfTotalBreakdown(
                    expectedTotal = ht1HExp,
                    predictedTotal = ht1HPred,
                    mostLikelyExactTotal = ht1HExact ?: ht1HPred,
                    over05Prob = ht1HO05 ?: 0.0,
                    over15Prob = ht1HO15 ?: 0.0
                ),
                secondHalf = HalfTotalBreakdown(
                    expectedTotal = ht2HExp,
                    predictedTotal = ht2HPred,
                    mostLikelyExactTotal = ht2HExact ?: ht2HPred,
                    over05Prob = ht2HO05 ?: 0.0,
                    over15Prob = ht2HO15 ?: 0.0
                )
            )
        } else {
            HalfTimePrediction(available = false, reason = htReason)
        }

        val hhPredName = highestHalfPred
        val hhPred = if (highestHalfAvailable && hhPredName != null) {
            HighestHalfPrediction(
                available = true,
                predicted = runCatching { HalfWinner.valueOf(hhPredName) }.getOrNull(),
                probabilities = HighestHalfProbabilities(
                    firstHalf = highestHalf1HProb ?: 0.0,
                    secondHalf = highestHalf2HProb ?: 0.0,
                    equal = highestHalfEqProb ?: 0.0
                )
            )
        } else {
            HighestHalfPrediction(available = false, reason = htReason)
        }

        val actScoreFT = actualScoreFT
        val actTotalFT = actualTotalFT
        val actOutcomeStr = actualOutcome1X2
        val actual = if (isSettled && actScoreFT != null && actTotalFT != null && actOutcomeStr != null) {
            ActualResult(
                scoreFT = actScoreFT,
                scoreHT = actualScoreHT,
                totalFT = actTotalFT,
                total1H = actualTotal1H,
                total2H = actualTotal2H,
                outcome1X2 = runCatching { PredictionOutcome.valueOf(actOutcomeStr) }
                    .getOrDefault(PredictionOutcome.DRAW),
                highestHalf = actualHighestHalf?.let { half ->
                    runCatching { HalfWinner.valueOf(half) }.getOrNull()
                }
            )
        } else null

        val eval = if (isSettled && eval1X2 != null) {
            PredictionEvaluation(
                correct1X2 = eval1X2,
                correctOver15 = evalOver15 ?: false,
                correctOver25 = evalOver25 ?: false,
                correctUnder25 = evalUnder25 ?: false,
                correctExactScore = evalExactScore ?: false,
                correctHighestHalf = evalHighestHalf,
                correct1HTotal = eval1HTotal,
                correct2HTotal = eval2HTotal
            )
        } else null

        return MatchPrediction(
            sufficientData = true,
            matchId = matchId,
            homeTeam = homeTeam,
            awayTeam = awayTeam,
            league = league,
            kickoffMillis = kickoffMillis,
            isDemo = isDemo,
            isSettled = isSettled,
            createdAtMillis = createdAtMillis,
            settledAtMillis = settledAtMillis,
            sampleSizes = SampleSizes(homeMatches, awayMatches, homeHTMatches, awayHTMatches),
            expectedGoalsFT = ExpectedGoalsFT(xgHome, xgAway, xgTotal),
            probabilities1X2 = Probabilities1X2(probHome, probDraw, probAway),
            predicted1X2 = runCatching { PredictionOutcome.valueOf(predicted1X2) }
                .getOrDefault(PredictionOutcome.DRAW),
            goalsMarket = GoalsMarketPrediction(
                over15Prob, over25Prob, under25Prob,
                predictedOver15, predictedOver25, predictedUnder25
            ),
            exactScore = ExactScorePrediction(exactScorePredicted, exactScoreProb, topScores),
            halfTimePrediction = htPred,
            highestHalfPrediction = hhPred,
            actualResult = actual,
            evaluation = eval
        )
    }

    companion object {
        fun fromDomain(p: MatchPrediction): PredictionEntity {
            val topArr = JSONArray().apply {
                p.exactScore?.topScores?.forEach { ts ->
                    put(JSONObject().put("score", ts.score).put("prob", ts.probability))
                }
            }
            val s = p.sampleSizes ?: SampleSizes(0, 0, 0, 0)
            val xg = p.expectedGoalsFT ?: ExpectedGoalsFT(0.0, 0.0, 0.0)
            val pr = p.probabilities1X2 ?: Probabilities1X2(0.0, 0.0, 0.0)
            val gm = p.goalsMarket ?: GoalsMarketPrediction(0.0, 0.0, 0.0, false, false, false)
            val ex = p.exactScore ?: ExactScorePrediction("0-0", 0.0, emptyList())
            val ht = p.halfTimePrediction
            val hh = p.highestHalfPrediction
            val act = p.actualResult
            val ev = p.evaluation

            return PredictionEntity(
                matchId = p.matchId,
                isDemo = p.isDemo,
                homeTeam = p.homeTeam,
                awayTeam = p.awayTeam,
                league = p.league,
                kickoffMillis = p.kickoffMillis,
                isSettled = p.isSettled,
                createdAtMillis = p.createdAtMillis,
                settledAtMillis = p.settledAtMillis,
                homeMatches = s.homeMatches,
                awayMatches = s.awayMatches,
                homeHTMatches = s.homeHTMatches,
                awayHTMatches = s.awayHTMatches,
                xgHome = xg.home,
                xgAway = xg.away,
                xgTotal = xg.total,
                probHome = pr.home,
                probDraw = pr.draw,
                probAway = pr.away,
                predicted1X2 = (p.predicted1X2 ?: PredictionOutcome.DRAW).name,
                over15Prob = gm.over15Prob,
                over25Prob = gm.over25Prob,
                under25Prob = gm.under25Prob,
                predictedOver15 = gm.predictedOver15,
                predictedOver25 = gm.predictedOver25,
                predictedUnder25 = gm.predictedUnder25,
                exactScorePredicted = ex.predicted,
                exactScoreProb = ex.probability,
                topScoresJson = topArr.toString(),
                htAvailable = ht?.available == true,
                htReason = ht?.reason,
                ht1HExp = ht?.firstHalf?.expectedTotal,
                ht1HPred = ht?.firstHalf?.predictedTotal,
                ht1HExact = ht?.firstHalf?.mostLikelyExactTotal,
                ht1HO05 = ht?.firstHalf?.over05Prob,
                ht1HO15 = ht?.firstHalf?.over15Prob,
                ht2HExp = ht?.secondHalf?.expectedTotal,
                ht2HPred = ht?.secondHalf?.predictedTotal,
                ht2HExact = ht?.secondHalf?.mostLikelyExactTotal,
                ht2HO05 = ht?.secondHalf?.over05Prob,
                ht2HO15 = ht?.secondHalf?.over15Prob,
                highestHalfAvailable = hh?.available == true,
                highestHalfPred = hh?.predicted?.name,
                highestHalf1HProb = hh?.probabilities?.firstHalf,
                highestHalf2HProb = hh?.probabilities?.secondHalf,
                highestHalfEqProb = hh?.probabilities?.equal,
                actualScoreFT = act?.scoreFT,
                actualScoreHT = act?.scoreHT,
                actualTotalFT = act?.totalFT,
                actualTotal1H = act?.total1H,
                actualTotal2H = act?.total2H,
                actualOutcome1X2 = act?.outcome1X2?.name,
                actualHighestHalf = act?.highestHalf?.name,
                eval1X2 = ev?.correct1X2,
                evalOver15 = ev?.correctOver15,
                evalOver25 = ev?.correctOver25,
                evalUnder25 = ev?.correctUnder25,
                evalExactScore = ev?.correctExactScore,
                evalHighestHalf = ev?.correctHighestHalf,
                eval1HTotal = ev?.correct1HTotal,
                eval2HTotal = ev?.correct2HTotal
            )
        }
    }
}
