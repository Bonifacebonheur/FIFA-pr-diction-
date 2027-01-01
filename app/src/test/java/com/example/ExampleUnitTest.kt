package com.example

import com.example.data.model.MatchItem
import com.example.data.model.MatchStatus
import com.example.data.model.TeamScore
import com.example.domain.PoissonPredictionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    private fun buildHistory(includeHT: Boolean): List<MatchItem> {
        val now = 1_700_000_000_000L
        return listOf(
            MatchItem("h1", "L", now - 10_000, MatchStatus.FINISHED, "Alpha", "Beta", TeamScore(3, 1), if (includeHT) TeamScore(1, 0) else null),
            MatchItem("h2", "L", now - 9_000, MatchStatus.FINISHED, "Alpha", "Gamma", TeamScore(2, 1), if (includeHT) TeamScore(1, 1) else null),
            MatchItem("h3", "L", now - 8_000, MatchStatus.FINISHED, "Delta", "Alpha", TeamScore(1, 2), if (includeHT) TeamScore(0, 1) else null),
            MatchItem("h4", "L", now - 7_000, MatchStatus.FINISHED, "Alpha", "Epsilon", TeamScore(4, 2), if (includeHT) TeamScore(2, 1) else null),
            MatchItem("h5", "L", now - 6_000, MatchStatus.FINISHED, "Alpha", "Zeta", TeamScore(2, 0), if (includeHT) TeamScore(0, 0) else null),
            MatchItem("b1", "L", now - 5_000, MatchStatus.FINISHED, "Beta", "Gamma", TeamScore(1, 2), if (includeHT) TeamScore(0, 1) else null),
            MatchItem("b2", "L", now - 4_000, MatchStatus.FINISHED, "Delta", "Beta", TeamScore(3, 1), if (includeHT) TeamScore(1, 0) else null),
            MatchItem("b3", "L", now - 3_000, MatchStatus.FINISHED, "Beta", "Epsilon", TeamScore(2, 2), if (includeHT) TeamScore(1, 1) else null),
            MatchItem("b4", "L", now - 2_000, MatchStatus.FINISHED, "Zeta", "Beta", TeamScore(1, 1), if (includeHT) TeamScore(0, 1) else null)
        )
    }

    @Test
    fun blocksPredictionWhenInsufficientHistory() {
        val upcoming = MatchItem("u1", "L", 1_700_000_000_000L, MatchStatus.UPCOMING, "Rookie", "Alpha")
        val pred = PoissonPredictionEngine.generatePrediction(upcoming, buildHistory(includeHT = true), minHistoryMatches = 5)
        assertFalse(pred.sufficientData)
        assertNotNull(pred.reason)
    }

    @Test
    fun generatesFullBiPoissonPredictionWithHalfTime() {
        val upcoming = MatchItem("u2", "L", 1_700_000_000_000L, MatchStatus.UPCOMING, "Alpha", "Beta")
        val pred = PoissonPredictionEngine.generatePrediction(upcoming, buildHistory(includeHT = true), minHistoryMatches = 5)
        assertTrue(pred.sufficientData)
        val probs = pred.probabilities1X2!!
        assertEquals(100.0, probs.home + probs.draw + probs.away, 0.5)
        assertTrue(pred.halfTimePrediction?.available == true)
        assertTrue(pred.highestHalfPrediction?.available == true)
        assertEquals(5, pred.exactScore?.topScores?.size)
    }

    @Test
    fun disablesHalfTimeWithoutInventingWhenMissingFromApi() {
        val upcoming = MatchItem("u3", "L", 1_700_000_000_000L, MatchStatus.UPCOMING, "Alpha", "Beta")
        val pred = PoissonPredictionEngine.generatePrediction(upcoming, buildHistory(includeHT = false), minHistoryMatches = 5)
        assertTrue(pred.sufficientData)
        assertFalse(pred.halfTimePrediction?.available == true)
        assertNull(pred.halfTimePrediction?.firstHalf)
        assertFalse(pred.highestHalfPrediction?.available == true)
    }

    @Test
    fun settlesPredictionAndComputesDashboardMetrics() {
        val upcoming = MatchItem("u4", "L", 1_700_000_000_000L, MatchStatus.UPCOMING, "Alpha", "Beta")
        val pred = PoissonPredictionEngine.generatePrediction(upcoming, buildHistory(includeHT = true), minHistoryMatches = 5)
        val finished = upcoming.copy(status = MatchStatus.FINISHED, scoreFT = TeamScore(3, 1), scoreHT = TeamScore(1, 0))
        val settled = PoissonPredictionEngine.settleSinglePrediction(pred, finished)
        assertNotNull(settled)
        assertTrue(settled!!.isSettled)
        val metrics = PoissonPredictionEngine.computeDashboardMetrics(listOf(settled))
        assertEquals(1, metrics.settledPredictions)
        assertEquals(0, metrics.pendingPredictions)
        assertEquals(1, metrics.outcome1X2.total)
    }
}
