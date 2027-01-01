package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.FilledTonalButton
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
import com.example.data.model.MarketMetric
import com.example.data.model.MatchPrediction
import com.example.ui.PredictorUiState
import com.example.ui.components.AccuracyTimelineChart
import com.example.ui.components.BarChartDatum
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.MarketAccuracyBarChart
import com.example.ui.components.PredictionChip
import com.example.ui.components.formatMatchDate
import com.example.ui.components.formatPct
import com.example.ui.theme.AmberDemo
import com.example.ui.theme.BlueAction
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonLoss
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.RoseChart
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletAccent

@Composable
fun HistoryScreen(
    state: PredictorUiState,
    onReconcile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val d = state.dashboard

    fun metricPair(m: MarketMetric): Pair<String, String> =
        if (m.total == 0) "--" to "0 vérifiée" else formatPct(m.rate) to "${m.hits}/${m.total} réussies"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("history_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tableau de bord réel",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = if (state.config.demoMode) {
                            "Espace Démo isolé des vraies stats"
                        } else {
                            "Statistiques réelles vérifiées"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.config.demoMode) AmberDemo else EmeraldSoft
                    )
                }
                FilledTonalButton(
                    onClick = onReconcile,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("reconcile_results_button"),
                    colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                        containerColor = EmeraldContainer,
                        contentColor = EmeraldSoft
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("  Vérifier", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // KPI Grid (2 cols)
        item(key = "kpi_grid_1") {
            val (m1, s1) = metricPair(d.outcome1X2)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiMetricCard(
                    label = "Prédictions totales",
                    value = "${d.totalPredictions}",
                    subtitle = "${d.settledPredictions} vér. / ${d.pendingPredictions} att.",
                    accentColor = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    label = "Réussite 1X2",
                    value = m1,
                    subtitle = s1,
                    accentColor = EmeraldSoft,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "kpi_grid_2") {
            val (m15, s15) = metricPair(d.over15)
            val (m25, s25) = metricPair(d.over25)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiMetricCard("Over 1.5", m15, s15, CyanAccent, Modifier.weight(1f))
                KpiMetricCard("Over 2.5", m25, s25, BlueAction, Modifier.weight(1f))
            }
        }

        item(key = "kpi_grid_3") {
            val (mu25, su25) = metricPair(d.under25)
            val (mex, sex) = metricPair(d.exactScore)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiMetricCard("Under 2.5", mu25, su25, AmberDemo, Modifier.weight(1f))
                KpiMetricCard("Score Exact", mex, sex, VioletAccent, Modifier.weight(1f))
            }
        }

        item(key = "kpi_grid_4") {
            val (mhh, shh) = metricPair(d.highestHalf)
            val ht1 = if (d.firstHalfTotal.total == 0) "--" else "${d.firstHalfTotal.rate?.toInt()}%"
            val ht2 = if (d.secondHalfTotal.total == 0) "--" else "${d.secondHalfTotal.rate?.toInt()}%"
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiMetricCard("MT + élevée", mhh, shh, RoseChart, Modifier.weight(1f))
                KpiMetricCard("Total 1MT / 2MT", "$ht1 / $ht2", "Exactitude par MT", EmeraldSoft, Modifier.weight(1f))
            }
        }

        // Bar Chart: Market accuracy
        item(key = "chart_markets") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, SlateOutline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Taux de réussite réel par marché (%)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    MarketAccuracyBarChart(
                        items = listOf(
                            BarChartDatum("1X2", d.outcome1X2.rate ?: 0.0, BlueAction),
                            BarChartDatum("O1.5", d.over15.rate ?: 0.0, EmeraldPrimary),
                            BarChartDatum("O2.5", d.over25.rate ?: 0.0, CyanAccent),
                            BarChartDatum("U2.5", d.under25.rate ?: 0.0, AmberDemo),
                            BarChartDatum("Exact", d.exactScore.rate ?: 0.0, VioletAccent),
                            BarChartDatum("MT+", d.highestHalf.rate ?: 0.0, RoseChart)
                        )
                    )
                }
            }
        }

        // Line Chart: Cumulative 1X2 accuracy
        item(key = "chart_timeline") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, SlateOutline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Évolution du taux de réussite 1X2 (%)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    AccuracyTimelineChart(points = d.timeline)
                }
            }
        }

        item(key = "history_title") {
            Text(
                text = "Historique complet (${state.historyPredictions.size})",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (state.historyPredictions.isEmpty()) {
            item(key = "empty_history") {
                EmptyStateCard(
                    title = "Aucune prédiction enregistrée",
                    description = "Analysez un match à venir depuis l'Accueil pour suivre sa réussite réelle ici."
                )
            }
        } else {
            items(state.historyPredictions, key = { "${it.matchId}_${it.isDemo}" }) { pred ->
                HistoryPredictionCard(pred = pred)
            }
        }

        item(key = "spacer") { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryPredictionCard(pred: MatchPrediction) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, SlateOutline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${pred.homeTeam} vs ${pred.awayTeam}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatMatchDate(pred.kickoffMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val p1x2 = pred.predicted1X2
                val probTxt = if (p1x2 != null && pred.probabilities1X2 != null) {
                    "${p1x2.shortLabel} (${formatPct(pred.probabilities1X2.forOutcome(p1x2))})"
                } else "--"
                Text(
                    text = "Préd. : $probTxt • Exact : ${pred.exactScore?.predicted ?: "--"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                if (pred.isSettled && pred.actualResult != null) {
                    Text(
                        text = "Réel : ${pred.actualResult.scoreFT}",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldSoft,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = SlateCardElevated,
                        border = BorderStroke(1.dp, SlateOutline)
                    ) {
                        Text(
                            text = "En attente",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            val htText = if (pred.halfTimePrediction?.available == true) {
                "1MT/2MT préd. : ${pred.halfTimePrediction.firstHalf?.predictedTotal} / ${pred.halfTimePrediction.secondHalf?.predictedTotal}"
            } else "1MT/2MT : N/D"
            val hhText = if (pred.highestHalfPrediction?.available == true && pred.highestHalfPrediction.predicted != null) {
                "MT+ : ${pred.highestHalfPrediction.predicted.shortLabel}"
            } else "MT+ : N/D"
            val realHt = pred.actualResult?.scoreHT?.let { " • MT réelle : $it" }.orEmpty()

            Text(
                text = "$htText • $hhText$realHt",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )

            pred.evaluation?.let { ev ->
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EvalBadge("1X2", ev.correct1X2)
                    EvalBadge("O1.5", ev.correctOver15)
                    EvalBadge("O2.5", ev.correctOver25)
                    EvalBadge("U2.5", ev.correctUnder25)
                    EvalBadge("Exact", ev.correctExactScore)
                    ev.correctHighestHalf?.let { EvalBadge("MT+", it) }
                }
            }
        }
    }
}

@Composable
private fun EvalBadge(label: String, hit: Boolean) {
    PredictionChip(
        text = if (hit) "✓ $label" else "✕ $label",
        bg = if (hit) EmeraldContainer else CrimsonContainer,
        border = if (hit) EmeraldPrimary.copy(alpha = 0.55f) else CrimsonLoss.copy(alpha = 0.5f),
        fg = if (hit) EmeraldSoft else CrimsonSoft
    )
}
