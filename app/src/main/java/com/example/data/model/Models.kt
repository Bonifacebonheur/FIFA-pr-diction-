package com.example.data.model

enum class ApiProviderType(val id: String, val displayName: String, val shortName: String) {
    BETSAPI("betsapi", "BetsAPI (eSoccer / FIFA Virtual)", "BetsAPI"),
    APIFOOTBALL("apifootball", "API-Football (API-Sports v3)", "API-Football"),
    CUSTOM("custom", "Fournisseur personnalisé (REST JSON)", "Custom REST");

    companion object {
        fun fromId(id: String): ApiProviderType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: BETSAPI
    }
}

enum class MatchStatus {
    UPCOMING,
    FINISHED,
    LIVE
}

enum class PredictionOutcome {
    HOME,
    DRAW,
    AWAY;

    val shortLabel: String
        get() = when (this) {
            HOME -> "1"
            DRAW -> "X"
            AWAY -> "2"
        }

    val frenchLabel: String
        get() = when (this) {
            HOME -> "Domicile (1)"
            DRAW -> "Nul (X)"
            AWAY -> "Extérieur (2)"
        }
}

enum class HalfWinner {
    FIRST_HALF,
    SECOND_HALF,
    EQUAL;

    val frenchLabel: String
        get() = when (this) {
            FIRST_HALF -> "1ère mi-temps"
            SECOND_HALF -> "2ème mi-temps"
            EQUAL -> "Égalité (1MT = 2MT)"
        }

    val shortLabel: String
        get() = when (this) {
            FIRST_HALF -> "1MT"
            SECOND_HALF -> "2MT"
            EQUAL -> "Égal"
        }
}

enum class AlertSeverity {
    SUCCESS,
    WARNING,
    ERROR,
    INFO
}

data class UiAlert(
    val message: String,
    val severity: AlertSeverity
)

data class ProviderOptions(
    val betsapiLeagueId: String = "",
    val apiFootballLeagueId: String = "",
    val apiFootballSeason: String = "2026",
    val customUpcomingUrl: String = "",
    val customResultsUrl: String = "",
    val customAuthHeader: String = "x-api-key"
)

data class AppConfig(
    val provider: ApiProviderType = ApiProviderType.BETSAPI,
    val hasApiKey: Boolean = false,
    val apiKeyMasked: String = "",
    val demoMode: Boolean = false,
    val minHistoryMatches: Int = 5,
    val providerOptions: ProviderOptions = ProviderOptions()
)

data class RawAppConfig(
    val provider: ApiProviderType,
    val apiKey: String,
    val demoMode: Boolean,
    val minHistoryMatches: Int,
    val providerOptions: ProviderOptions
)

data class TeamScore(
    val home: Int,
    val away: Int
) {
    val total: Int get() = home + away
    fun formatted(): String = "$home-$away"
}

data class MatchItem(
    val id: String,
    val league: String,
    val kickoffMillis: Long,
    val status: MatchStatus,
    val homeTeam: String,
    val awayTeam: String,
    val scoreFT: TeamScore? = null,
    val scoreHT: TeamScore? = null
)

data class MatchDataset(
    val upcoming: List<MatchItem>,
    val finished: List<MatchItem>
) {
    val teams: List<String>
        get() = buildSet {
            upcoming.forEach {
                if (it.homeTeam.isNotBlank()) add(it.homeTeam)
                if (it.awayTeam.isNotBlank()) add(it.awayTeam)
            }
            finished.forEach {
                if (it.homeTeam.isNotBlank()) add(it.homeTeam)
                if (it.awayTeam.isNotBlank()) add(it.awayTeam)
            }
        }.sorted()
}

data class TeamStats(
    val teamName: String,
    val totalMatches: Int,
    val htMatchesCount: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val winRate: Double,
    val avgScoredFT: Double,
    val avgConcededFT: Double,
    val avgScored1H: Double?,
    val avgConceded1H: Double?,
    val avgScored2H: Double?,
    val avgConceded2H: Double?,
    val over15Rate: Double,
    val over25Rate: Double,
    val form: List<String>, // "V", "N", "D"
    val recentMatches: List<MatchItem>
)

data class Probabilities1X2(
    val home: Double,
    val draw: Double,
    val away: Double
) {
    fun forOutcome(outcome: PredictionOutcome): Double = when (outcome) {
        PredictionOutcome.HOME -> home
        PredictionOutcome.DRAW -> draw
        PredictionOutcome.AWAY -> away
    }
}

data class GoalsMarketPrediction(
    val over15Prob: Double,
    val over25Prob: Double,
    val under25Prob: Double,
    val predictedOver15: Boolean,
    val predictedOver25: Boolean,
    val predictedUnder25: Boolean
)

data class TopScore(
    val score: String,
    val probability: Double
)

data class ExactScorePrediction(
    val predicted: String,
    val probability: Double,
    val topScores: List<TopScore>
)

data class HalfTotalBreakdown(
    val expectedTotal: Double,
    val predictedTotal: Int,
    val mostLikelyExactTotal: Int,
    val over05Prob: Double,
    val over15Prob: Double
)

data class HalfTimePrediction(
    val available: Boolean,
    val reason: String? = null,
    val firstHalf: HalfTotalBreakdown? = null,
    val secondHalf: HalfTotalBreakdown? = null
)

data class HighestHalfProbabilities(
    val firstHalf: Double,
    val secondHalf: Double,
    val equal: Double
)

data class HighestHalfPrediction(
    val available: Boolean,
    val reason: String? = null,
    val predicted: HalfWinner? = null,
    val probabilities: HighestHalfProbabilities? = null
)

data class SampleSizes(
    val homeMatches: Int,
    val awayMatches: Int,
    val homeHTMatches: Int,
    val awayHTMatches: Int
)

data class ExpectedGoalsFT(
    val home: Double,
    val away: Double,
    val total: Double
)

data class ActualResult(
    val scoreFT: String,
    val scoreHT: String?,
    val totalFT: Int,
    val total1H: Int?,
    val total2H: Int?,
    val outcome1X2: PredictionOutcome,
    val highestHalf: HalfWinner?
)

data class PredictionEvaluation(
    val correct1X2: Boolean,
    val correctOver15: Boolean,
    val correctOver25: Boolean,
    val correctUnder25: Boolean,
    val correctExactScore: Boolean,
    val correctHighestHalf: Boolean?,
    val correct1HTotal: Boolean?,
    val correct2HTotal: Boolean?
)

data class MatchPrediction(
    val sufficientData: Boolean,
    val reason: String? = null,
    val matchId: String,
    val homeTeam: String,
    val awayTeam: String,
    val league: String,
    val kickoffMillis: Long,
    val isDemo: Boolean = false,
    val isSettled: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val settledAtMillis: Long? = null,
    val sampleSizes: SampleSizes? = null,
    val expectedGoalsFT: ExpectedGoalsFT? = null,
    val probabilities1X2: Probabilities1X2? = null,
    val predicted1X2: PredictionOutcome? = null,
    val goalsMarket: GoalsMarketPrediction? = null,
    val exactScore: ExactScorePrediction? = null,
    val halfTimePrediction: HalfTimePrediction? = null,
    val highestHalfPrediction: HighestHalfPrediction? = null,
    val actualResult: ActualResult? = null,
    val evaluation: PredictionEvaluation? = null
)

data class MarketMetric(
    val rate: Double?, // 0.0..100.0
    val hits: Int,
    val total: Int
)

data class TimelinePoint(
    val label: String,
    val accuracy1X2: Double
)

data class DashboardMetrics(
    val totalPredictions: Int,
    val pendingPredictions: Int,
    val settledPredictions: Int,
    val outcome1X2: MarketMetric,
    val over15: MarketMetric,
    val over25: MarketMetric,
    val under25: MarketMetric,
    val exactScore: MarketMetric,
    val highestHalf: MarketMetric,
    val firstHalfTotal: MarketMetric,
    val secondHalfTotal: MarketMetric,
    val timeline: List<TimelinePoint>
)
