package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.SecureConfigStore
import com.example.data.model.AlertSeverity
import com.example.data.model.ApiProviderType
import com.example.data.model.AppConfig
import com.example.data.model.DashboardMetrics
import com.example.data.model.MatchItem
import com.example.data.model.MatchPrediction
import com.example.data.model.ProviderOptions
import com.example.data.model.TeamStats
import com.example.data.model.UiAlert
import com.example.data.repository.PredictorRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppDestination(val label: String) {
    HOME("Accueil"),
    MATCHES("Matchs"),
    TEAMS("Équipes"),
    HISTORY("Succès"),
    SETTINGS("API")
}

data class PredictorUiState(
    val config: AppConfig = AppConfig(),
    val currentTab: AppDestination = AppDestination.HOME,
    val isLoading: Boolean = false,
    val isTestingConnection: Boolean = false,
    val predictingMatchIds: Set<String> = emptySet(),
    val upcomingMatches: List<MatchItem> = emptyList(),
    val finishedMatches: List<MatchItem> = emptyList(),
    val teams: List<String> = emptyList(),
    val inlinePredictions: Map<String, MatchPrediction> = emptyMap(),
    val historyPredictions: List<MatchPrediction> = emptyList(),
    val dashboard: DashboardMetrics = DashboardMetrics(
        totalPredictions = 0,
        pendingPredictions = 0,
        settledPredictions = 0,
        outcome1X2 = com.example.data.model.MarketMetric(null, 0, 0),
        over15 = com.example.data.model.MarketMetric(null, 0, 0),
        over25 = com.example.data.model.MarketMetric(null, 0, 0),
        under25 = com.example.data.model.MarketMetric(null, 0, 0),
        exactScore = com.example.data.model.MarketMetric(null, 0, 0),
        highestHalf = com.example.data.model.MarketMetric(null, 0, 0),
        firstHalfTotal = com.example.data.model.MarketMetric(null, 0, 0),
        secondHalfTotal = com.example.data.model.MarketMetric(null, 0, 0),
        timeline = emptyList()
    ),
    val selectedTeamA: String? = null,
    val selectedTeamB: String? = null,
    val teamAStats: TeamStats? = null,
    val teamBStats: TeamStats? = null,
    val alert: UiAlert? = null,
    val lastUpdatedMillis: Long? = null
)

class PredictorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: PredictorRepository by lazy {
        val db = AppDatabase.getInstance(application)
        PredictorRepository(
            configStore = SecureConfigStore(application),
            predictionDao = db.predictionDao()
        )
    }

    private val _uiState = MutableStateFlow(PredictorUiState())
    val uiState: StateFlow<PredictorUiState> = _uiState.asStateFlow()

    private var historyObserverJob: Job? = null

    init {
        val initialConfig = repository.getPublicConfig()
        _uiState.update { it.copy(config = initialConfig) }
        observeHistoryForCurrentMode(initialConfig.demoMode)
        if (initialConfig.demoMode || initialConfig.hasApiKey) {
            refreshAll(seedDemoIfEmpty = initialConfig.demoMode)
        }
    }

    private fun observeHistoryForCurrentMode(isDemo: Boolean) {
        historyObserverJob?.cancel()
        historyObserverJob = viewModelScope.launch {
            repository.observePredictions(isDemo).collect { list ->
                val dashboard = repository.computeDashboard(list)
                val persistedByMatch = list.associateBy { it.matchId }
                _uiState.update { state ->
                    val mergedInline = state.inlinePredictions
                        .filterValues { it.isDemo == isDemo }
                        .toMutableMap()
                    persistedByMatch.forEach { (id, pred) ->
                        mergedInline[id] = pred
                    }
                    state.copy(
                        historyPredictions = list,
                        dashboard = dashboard,
                        inlinePredictions = mergedInline
                    )
                }
            }
        }
    }

    fun selectTab(tab: AppDestination) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun dismissAlert() {
        _uiState.update { it.copy(alert = null) }
    }

    fun refreshAll(seedDemoIfEmpty: Boolean = false) {
        val cfg = repository.getPublicConfig()
        _uiState.update { it.copy(config = cfg, isLoading = true, alert = null) }

        if (!cfg.demoMode && !cfg.hasApiKey && cfg.provider != ApiProviderType.CUSTOM) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    upcomingMatches = emptyList(),
                    finishedMatches = emptyList(),
                    teams = emptyList(),
                    alert = UiAlert(
                        message = "Aucune clé API configurée. Ajoutez votre clé dans l'onglet API ou activez le Mode Démonstration pour explorer l'application.",
                        severity = AlertSeverity.INFO
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            runCatching {
                val result = repository.fetchAndReconcileMatches()
                if (cfg.demoMode && seedDemoIfEmpty) {
                    repository.seedDemoEvaluatedExamplesIfEmpty(result.dataset)
                }
                result
            }.onSuccess { result ->
                val teams = result.dataset.teams
                val currentA = _uiState.value.selectedTeamA?.takeIf { it in teams } ?: teams.firstOrNull()
                val currentB = _uiState.value.selectedTeamB?.takeIf { it in teams }
                    ?: teams.getOrNull(1)
                val statsA = currentA?.let { repository.analyzeTeam(it, result.dataset.finished) }
                val statsB = currentB?.let { repository.analyzeTeam(it, result.dataset.finished) }

                val alert = if (result.settledNow > 0) {
                    UiAlert(
                        message = "${result.settledNow} prédiction(s) vérifiée(s) automatiquement avec les résultats finaux.",
                        severity = AlertSeverity.SUCCESS
                    )
                } else null

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        upcomingMatches = result.dataset.upcoming,
                        finishedMatches = result.dataset.finished,
                        teams = teams,
                        selectedTeamA = currentA,
                        selectedTeamB = currentB,
                        teamAStats = statsA,
                        teamBStats = statsB,
                        alert = alert,
                        lastUpdatedMillis = System.currentTimeMillis()
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        upcomingMatches = emptyList(),
                        finishedMatches = emptyList(),
                        teams = emptyList(),
                        alert = UiAlert(
                            message = "Impossible de récupérer les données API : ${err.message ?: "Erreur réseau"}. Vérifiez votre clé dans l'onglet API ou activez le Mode Démonstration.",
                            severity = AlertSeverity.ERROR
                        )
                    )
                }
            }
        }
    }

    fun predictMatch(match: MatchItem) {
        val finished = _uiState.value.finishedMatches
        _uiState.update { it.copy(predictingMatchIds = it.predictingMatchIds + match.id) }

        viewModelScope.launch {
            runCatching {
                repository.predictAndSave(match, finished)
            }.onSuccess { prediction ->
                _uiState.update { state ->
                    state.copy(
                        predictingMatchIds = state.predictingMatchIds - match.id,
                        inlinePredictions = state.inlinePredictions + (match.id to prediction),
                        alert = if (!prediction.sufficientData) {
                            UiAlert(
                                message = "Prédiction bloquée : données historiques insuffisantes pour ${match.homeTeam} ou ${match.awayTeam}.",
                                severity = AlertSeverity.WARNING
                            )
                        } else {
                            UiAlert(
                                message = "Prédiction calculée pour ${match.homeTeam} vs ${match.awayTeam}.",
                                severity = AlertSeverity.SUCCESS
                            )
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        predictingMatchIds = it.predictingMatchIds - match.id,
                        alert = UiAlert(
                            message = "Erreur lors du calcul : ${err.message ?: "Erreur inconnue"}",
                            severity = AlertSeverity.ERROR
                        )
                    )
                }
            }
        }
    }

    fun selectTeamA(team: String) {
        val stats = repository.analyzeTeam(team, _uiState.value.finishedMatches)
        _uiState.update { it.copy(selectedTeamA = team, teamAStats = stats) }
    }

    fun selectTeamB(team: String?) {
        val stats = team?.let { repository.analyzeTeam(it, _uiState.value.finishedMatches) }
        _uiState.update { it.copy(selectedTeamB = team, teamBStats = stats) }
    }

    fun saveApiConfig(
        provider: ApiProviderType,
        newApiKey: String,
        minHistoryMatches: Int,
        options: ProviderOptions
    ) {
        val updated = repository.saveConfig(
            provider = provider,
            newApiKey = newApiKey.takeIf { it.isNotBlank() },
            clearApiKey = false,
            minHistoryMatches = minHistoryMatches,
            options = options
        )
        _uiState.update {
            it.copy(
                config = updated,
                alert = UiAlert(
                    message = "Configuration enregistrée en local avec chiffrement matériel (Android Keystore).",
                    severity = AlertSeverity.SUCCESS
                )
            )
        }
        refreshAll(seedDemoIfEmpty = false)
    }

    fun testApiConnection() {
        _uiState.update { it.copy(isTestingConnection = true, alert = null) }
        viewModelScope.launch {
            runCatching { repository.testConnection() }
                .onSuccess { ds ->
                    val mode = if (_uiState.value.config.demoMode) "MODE DÉMO" else "API RÉELLE"
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            alert = UiAlert(
                                message = "Connexion réussie ($mode) : ${ds.upcoming.size} à venir, ${ds.finished.size} terminés.",
                                severity = AlertSeverity.SUCCESS
                            )
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            alert = UiAlert(
                                message = "Échec de connexion : ${err.message ?: "Vérifiez votre clé et vos paramètres."}",
                                severity = AlertSeverity.ERROR
                            )
                        )
                    }
                }
        }
    }

    fun clearApiKey() {
        val updated = repository.clearApiKey()
        _uiState.update {
            it.copy(
                config = updated,
                alert = UiAlert(
                    message = "Clé API supprimée du stockage chiffré.",
                    severity = AlertSeverity.WARNING
                )
            )
        }
    }

    fun setDemoMode(enabled: Boolean) {
        val updated = repository.setDemoMode(enabled)
        _uiState.update {
            it.copy(
                config = updated,
                inlinePredictions = emptyMap(),
                upcomingMatches = emptyList(),
                finishedMatches = emptyList(),
                teams = emptyList(),
                selectedTeamA = null,
                selectedTeamB = null,
                teamAStats = null,
                teamBStats = null,
                alert = UiAlert(
                    message = if (enabled) {
                        "Mode Démonstration activé (données strictement isolées des vraies statistiques)."
                    } else {
                        "Mode Réel activé (API externe)."
                    },
                    severity = if (enabled) AlertSeverity.WARNING else AlertSeverity.INFO
                )
            )
        }
        observeHistoryForCurrentMode(enabled)
        refreshAll(seedDemoIfEmpty = enabled)
    }

    fun resetDemoHistory() {
        viewModelScope.launch {
            repository.resetDemoHistory()
            _uiState.update {
                it.copy(
                    inlinePredictions = emptyMap(),
                    alert = UiAlert(
                        message = "Historique du Mode Démonstration réinitialisé.",
                        severity = AlertSeverity.SUCCESS
                    )
                )
            }
        }
    }
}
