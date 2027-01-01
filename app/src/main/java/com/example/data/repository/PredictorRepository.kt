package com.example.data.repository

import com.example.data.local.PredictionDao
import com.example.data.local.PredictionEntity
import com.example.data.local.SecureConfigStore
import com.example.data.model.ApiProviderType
import com.example.data.model.AppConfig
import com.example.data.model.DashboardMetrics
import com.example.data.model.MatchDataset
import com.example.data.model.MatchItem
import com.example.data.model.MatchPrediction
import com.example.data.model.ProviderOptions
import com.example.data.model.TeamStats
import com.example.data.network.MatchProviderFactory
import com.example.domain.PoissonPredictionEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class RefreshResult(
    val dataset: MatchDataset,
    val settledNow: Int
)

class PredictorRepository(
    private val configStore: SecureConfigStore,
    private val predictionDao: PredictionDao
) {
    fun getPublicConfig(): AppConfig = configStore.readPublicConfig()

    fun saveConfig(
        provider: ApiProviderType,
        newApiKey: String?,
        clearApiKey: Boolean,
        minHistoryMatches: Int,
        options: ProviderOptions
    ): AppConfig = configStore.saveConfig(provider, newApiKey, clearApiKey, minHistoryMatches, options)

    fun setDemoMode(enabled: Boolean): AppConfig = configStore.setDemoMode(enabled)

    fun clearApiKey(): AppConfig = configStore.clearApiKey()

    fun observePredictions(isDemo: Boolean): Flow<List<MatchPrediction>> =
        predictionDao.observePredictions(isDemo).map { list -> list.map { it.toDomain() } }

    fun computeDashboard(predictions: List<MatchPrediction>): DashboardMetrics =
        PoissonPredictionEngine.computeDashboardMetrics(predictions)

    suspend fun testConnection(): MatchDataset {
        val raw = configStore.readRawConfig()
        val provider = MatchProviderFactory.create(raw)
        return provider.fetchData()
    }

    suspend fun fetchAndReconcileMatches(): RefreshResult {
        val raw = configStore.readRawConfig()
        val provider = MatchProviderFactory.create(raw)
        val dataset = provider.fetchData()

        val finishedById = dataset.finished.associateBy { it.id }
        val existing = predictionDao.getPredictionsOnce(raw.demoMode).map { it.toDomain() }

        val toUpdate = mutableListOf<PredictionEntity>()
        for (pred in existing) {
            if (pred.isSettled) continue
            val realMatch = finishedById[pred.matchId] ?: continue
            val settled = PoissonPredictionEngine.settleSinglePrediction(pred, realMatch) ?: continue
            toUpdate.add(PredictionEntity.fromDomain(settled))
        }
        if (toUpdate.isNotEmpty()) {
            predictionDao.upsertAll(toUpdate)
        }

        return RefreshResult(dataset = dataset, settledNow = toUpdate.size)
    }

    suspend fun predictAndSave(
        match: MatchItem,
        finishedMatches: List<MatchItem>
    ): MatchPrediction {
        val raw = configStore.readRawConfig()
        val prediction = PoissonPredictionEngine.generatePrediction(
            match = match,
            finishedMatches = finishedMatches,
            minHistoryMatches = raw.minHistoryMatches,
            isDemo = raw.demoMode
        )

        if (prediction.sufficientData) {
            val existing = predictionDao.getById(match.id, raw.demoMode)
            // Ne pas écraser une prédiction déjà vérifiée (settled)
            if (existing == null || !existing.isSettled) {
                predictionDao.upsert(PredictionEntity.fromDomain(prediction))
            }
        }
        return prediction
    }

    fun analyzeTeam(teamName: String, finishedMatches: List<MatchItem>): TeamStats =
        PoissonPredictionEngine.analyzeTeamPerformance(teamName, finishedMatches)

    suspend fun resetDemoHistory() {
        predictionDao.clearByMode(isDemo = true)
    }

    /**
     * En mode démonstration uniquement, permet de générer et réconcilier immédiatement
     * les 3 matchs historiques démo pour illustrer le tableau de bord de réussite.
     */
    suspend fun seedDemoEvaluatedExamplesIfEmpty(dataset: MatchDataset) {
        val existing = predictionDao.getPredictionsOnce(isDemo = true)
        if (existing.isNotEmpty()) return

        val demoIds = listOf("demo_s1", "demo_s2", "demo_s3")
        val demoMatches = dataset.finished.filter { it.id in demoIds }
        val baseHistory = dataset.finished.filter { it.id !in demoIds }

        val toInsert = mutableListOf<PredictionEntity>()
        var offset = 3
        for (match in demoMatches) {
            val pred = PoissonPredictionEngine.generatePrediction(
                match = match,
                finishedMatches = baseHistory,
                minHistoryMatches = 3,
                isDemo = true
            ).copy(createdAtMillis = System.currentTimeMillis() - offset * 10 * 60_000L)
            offset--
            if (!pred.sufficientData) continue
            val settled = PoissonPredictionEngine.settleSinglePrediction(pred, match) ?: pred
            toInsert.add(PredictionEntity.fromDomain(settled))
        }
        if (toInsert.isNotEmpty()) {
            predictionDao.upsertAll(toInsert)
        }
    }
}
