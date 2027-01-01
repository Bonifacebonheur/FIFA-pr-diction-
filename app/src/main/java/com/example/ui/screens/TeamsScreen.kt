package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.TeamStats
import com.example.ui.PredictorUiState
import com.example.ui.components.ComparisonGroup
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FormBadgesRow
import com.example.ui.components.TeamHalvesComparisonChart
import com.example.ui.components.formatPct
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.MonoScoreStyle
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TeamsScreen(
    state: PredictorUiState,
    onSelectTeamA: (String) -> Unit,
    onSelectTeamB: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("teams_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            Text(
                text = "Analyse historique des équipes",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
        }

        if (state.teams.isEmpty()) {
            item(key = "empty") {
                EmptyStateCard(
                    title = "Aucune équipe disponible",
                    description = "Chargez des matchs réels via votre API ou activez le Mode Démonstration pour comparer les statistiques historiques."
                )
            }
            return@LazyColumn
        }

        item(key = "selectors") {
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
                    TeamDropdownSelector(
                        label = "Équipe 1 (principale)",
                        selected = state.selectedTeamA.orEmpty(),
                        options = state.teams,
                        onSelect = { onSelectTeamA(it) },
                        testTag = "team_a_dropdown"
                    )
                    TeamDropdownSelector(
                        label = "Équipe 2 (comparaison optionnelle)",
                        selected = state.selectedTeamB ?: "Aucune",
                        options = listOf("Aucune") + state.teams,
                        onSelect = { onSelectTeamB(if (it == "Aucune") null else it) },
                        testTag = "team_b_dropdown"
                    )
                }
            }
        }

        state.teamAStats?.let { statsA ->
            item(key = "team_a_card") {
                TeamStatsCard(stats = statsA, accent = EmeraldSoft)
            }
        }

        state.teamBStats?.let { statsB ->
            item(key = "team_b_card") {
                TeamStatsCard(stats = statsB, accent = CyanAccent)
            }
        }

        state.teamAStats?.let { statsA ->
            item(key = "chart") {
                val statsB = state.teamBStats
                val seriesLabels = buildList {
                    add("${statsA.teamName.substringBefore(" (")} (M)")
                    add("${statsA.teamName.substringBefore(" (")} (E)")
                    if (statsB != null) {
                        add("${statsB.teamName.substringBefore(" (")} (M)")
                    }
                }
                val groups = listOf(
                    ComparisonGroup(
                        category = "1ère MT",
                        values = buildList {
                            add(statsA.avgScored1H ?: 0.0)
                            add(statsA.avgConceded1H ?: 0.0)
                            if (statsB != null) add(statsB.avgScored1H ?: 0.0)
                        }
                    ),
                    ComparisonGroup(
                        category = "2ème MT",
                        values = buildList {
                            add(statsA.avgScored2H ?: 0.0)
                            add(statsA.avgConceded2H ?: 0.0)
                            if (statsB != null) add(statsB.avgScored2H ?: 0.0)
                        }
                    ),
                    ComparisonGroup(
                        category = "Complet",
                        values = buildList {
                            add(statsA.avgScoredFT)
                            add(statsA.avgConcededFT)
                            if (statsB != null) add(statsB.avgScoredFT)
                        }
                    )
                )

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
                            text = "Comparatif buts par mi-temps (M = Marqués, E = Encaissés)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        TeamHalvesComparisonChart(
                            groups = groups,
                            seriesLabels = seriesLabels
                        )
                    }
                }
            }
        }

        item(key = "spacer") { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TeamDropdownSelector(
    label: String,
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SlateCardElevated,
                unfocusedContainerColor = SlateCardElevated,
                focusedBorderColor = EmeraldPrimary,
                unfocusedBorderColor = SlateOutline
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .testTag(testTag)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun TeamStatsCard(stats: TeamStats, accent: androidx.compose.ui.graphics.Color) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, SlateOutline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stats.teamName,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${stats.totalMatches} match(s) • ${stats.wins}V / ${stats.draws}N / ${stats.losses}D • ${formatPct(stats.winRate)} victoires",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            FormBadgesRow(form = stats.form)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCell("Marqués / m.", "${stats.avgScoredFT}", Modifier.weight(1f))
                StatCell("Encaissés / m.", "${stats.avgConcededFT}", Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCell("1MT marqués", stats.avgScored1H?.toString() ?: "N/D", Modifier.weight(1f))
                StatCell("2MT marqués", stats.avgScored2H?.toString() ?: "N/D", Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCell("Taux Over 1.5", formatPct(stats.over15Rate), Modifier.weight(1f))
                StatCell("Taux Over 2.5", formatPct(stats.over25Rate), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = SlateCardElevated,
        border = BorderStroke(1.dp, SlateOutline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(value, style = MonoScoreStyle, color = TextPrimary)
        }
    }
}
