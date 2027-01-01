package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MatchItem
import com.example.data.model.MatchPrediction
import com.example.ui.PredictorUiState
import com.example.ui.components.AlertBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HeroStadiumBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.PredictionBreakdownPanel
import com.example.ui.components.formatMatchDate
import com.example.ui.components.formatPct
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.OnEmeraldDark
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletAccent

@Composable
fun HomeScreen(
    state: PredictorUiState,
    onPredictMatch: (MatchItem) -> Unit,
    onOpenSettings: () -> Unit,
    onEnableDemo: () -> Unit,
    onDismissAlert: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accMetric = state.dashboard.outcome1X2
    val accText = if (accMetric.total > 0) {
        "${formatPct(accMetric.rate)}"
    } else "--"
    val accSub = if (accMetric.total > 0) {
        "${accMetric.hits}/${accMetric.total} vérifiées"
    } else "0 vérifiée"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "hero") {
            HeroStadiumBanner(
                config = state.config,
                upcomingCount = state.upcomingMatches.size,
                accuracyLabel = accText
            )
        }

        item(key = "alert") {
            AlertBanner(alert = state.alert, onDismiss = onDismissAlert)
        }

        item(key = "kpi_row_1") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiMetricCard(
                    label = "Matchs à venir",
                    value = "${state.upcomingMatches.size}",
                    subtitle = "FIFA Virtuels",
                    accentColor = CyanAccent,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    label = "Résultats en base",
                    value = "${state.finishedMatches.size}",
                    subtitle = "Historique réel",
                    accentColor = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "kpi_row_2") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiMetricCard(
                    label = "Réussite 1X2",
                    value = accText,
                    subtitle = accSub,
                    accentColor = EmeraldSoft,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    label = "Seuil min. requis",
                    value = "${state.config.minHistoryMatches} m.",
                    subtitle = "Par équipe",
                    accentColor = VioletAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "section_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Matchs FIFA Virtuels à venir",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = EmeraldPrimary
                    )
                }
            }
        }

        if (state.upcomingMatches.isEmpty() && !state.isLoading) {
            item(key = "empty_home") {
                val noKeyConfigured = !state.config.demoMode && !state.config.hasApiKey
                EmptyStateCard(
                    title = if (noKeyConfigured) {
                        "Connectez votre API"
                    } else {
                        "Aucun match à venir"
                    },
                    description = if (noKeyConfigured) {
                        "Ajoutez votre clé API (BetsAPI, API-Football ou REST personnalisé) pour analyser des données réelles, ou activez le Mode Démonstration isolé."
                    } else {
                        "Aucun match FIFA virtuel n'est disponible actuellement depuis votre fournisseur. Essayez d'actualiser ou vérifiez la ligue."
                    },
                    actionLabel = if (noKeyConfigured) "Activer le Mode Démonstration" else "Configurer l'API",
                    onAction = if (noKeyConfigured) onEnableDemo else onOpenSettings,
                    secondaryLabel = if (noKeyConfigured) "Configurer ma clé API" else null,
                    onSecondary = if (noKeyConfigured) onOpenSettings else null
                )
            }
        } else {
            items(
                items = state.upcomingMatches,
                key = { it.id }
            ) { match ->
                UpcomingMatchCard(
                    match = match,
                    prediction = state.inlinePredictions[match.id],
                    isPredicting = match.id in state.predictingMatchIds,
                    onPredict = { onPredictMatch(match) }
                )
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun UpcomingMatchCard(
    match: MatchItem,
    prediction: MatchPrediction?,
    isPredicting: Boolean,
    onPredict: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("match_card_${match.id}"),
        shape = RoundedCornerShape(18.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, SlateOutline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = match.league,
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatMatchDate(match.kickoffMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = match.homeTeam,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SlateCardElevated,
                    border = BorderStroke(1.dp, SlateOutline)
                ) {
                    Text(
                        text = "VS",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = match.awayTeam,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            AnimatedVisibility(visible = prediction != null) {
                prediction?.let { PredictionBreakdownPanel(prediction = it) }
            }

            Button(
                onClick = onPredict,
                enabled = !isPredicting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (prediction == null) EmeraldPrimary else SlateCardElevated,
                    contentColor = if (prediction == null) OnEmeraldDark else TextPrimary
                ),
                border = if (prediction != null) BorderStroke(1.dp, SlateOutline) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("predict_button_${match.id}")
            ) {
                if (isPredicting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = OnEmeraldDark
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Calcul statistique...")
                } else {
                    Icon(
                        imageVector = if (prediction == null) Icons.Rounded.AutoGraph else Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (prediction == null) "Analyser & Prédire" else "Recalculer la prédiction",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
