package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AlertSeverity
import com.example.data.model.AppConfig
import com.example.data.model.MatchPrediction
import com.example.data.model.PredictionOutcome
import com.example.data.model.UiAlert
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDemo
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonLoss
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoScoreStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletAccent
import com.example.ui.theme.VioletContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatMatchDate(millis: Long): String {
    return try {
        val sdf = SimpleDateFormat("dd/MM • HH:mm", Locale.FRANCE)
        sdf.format(Date(millis))
    } catch (_: Exception) {
        "--"
    }
}

fun formatPct(value: Double?): String =
    if (value == null) "--" else String.format(Locale.US, "%.1f%%", value)

@Composable
fun ModeStatusBanner(config: AppConfig, modifier: Modifier = Modifier) {
    val bgColor: Color
    val borderColor: Color
    val contentColor: Color
    val label: String

    when {
        config.demoMode -> {
            bgColor = AmberContainer
            borderColor = AmberDemo.copy(alpha = 0.55f)
            contentColor = AmberSoft
            label = "MODE DÉMO • Données isolées"
        }
        config.hasApiKey || config.provider.id == "custom" -> {
            bgColor = EmeraldContainer
            borderColor = EmeraldPrimary.copy(alpha = 0.5f)
            contentColor = EmeraldSoft
            label = "MODE RÉEL • ${config.provider.shortName}"
        }
        else -> {
            bgColor = CyanContainer
            borderColor = CyanAccent.copy(alpha = 0.45f)
            contentColor = CyanAccent
            label = "MODE RÉEL • Clé requise"
        }
    }

    Surface(
        modifier = modifier.testTag("mode_status_banner"),
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(contentColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun HeroStadiumBanner(
    config: AppConfig,
    upcomingCount: Int,
    accuracyLabel: String,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_stadium_hero_1798549879412)
    } else null

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(164.dp),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, SlateOutline),
        color = SlateCard
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = R.drawable.img_stadium_hero_1798549879412,
                contentDescription = "Stade FIFA virtuel",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ObsidianBg.copy(alpha = 0.94f),
                                ObsidianBg.copy(alpha = 0.72f),
                                ObsidianBg.copy(alpha = 0.25f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                ModeStatusBanner(config = config)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Analyse Poisson Bi-Mi-Temps",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "$upcomingCount match(s) à venir • Réussite 1X2 : $accuracyLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun AlertBanner(
    alert: UiAlert?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = alert != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        alert ?: return@AnimatedVisibility
        val (bg, border, fg, icon) = when (alert.severity) {
            AlertSeverity.SUCCESS -> Quad(EmeraldContainer, EmeraldPrimary.copy(alpha = 0.6f), EmeraldSoft, Icons.Rounded.CheckCircle)
            AlertSeverity.WARNING -> Quad(AmberContainer, AmberDemo.copy(alpha = 0.6f), AmberSoft, Icons.Rounded.WarningAmber)
            AlertSeverity.ERROR -> Quad(CrimsonContainer, CrimsonLoss.copy(alpha = 0.6f), CrimsonSoft, Icons.Rounded.ErrorOutline)
            AlertSeverity.INFO -> Quad(CyanContainer, CyanAccent.copy(alpha = 0.55f), CyanAccent, Icons.Rounded.Info)
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("alert_banner"),
            shape = RoundedCornerShape(14.dp),
            color = bg,
            border = BorderStroke(1.dp, border)
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = alert.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = fg,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_alert_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Fermer l'alerte",
                        tint = fg,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun KpiMetricCard(
    label: String,
    value: String,
    subtitle: String? = null,
    accentColor: Color = EmeraldSoft,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, SlateOutline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MonoMetricStyle,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun FormBadgesRow(form: List<String>, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (form.isEmpty()) {
            Text("Aucun match récent", style = MaterialTheme.typography.bodySmall, color = TextMuted)
        } else {
            form.forEach { code ->
                val (bg, fg) = when (code) {
                    "V" -> EmeraldContainer to EmeraldSoft
                    "D" -> CrimsonContainer to CrimsonSoft
                    else -> SlateCardElevated to TextSecondary
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = bg,
                    border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
                ) {
                    Box(
                        modifier = Modifier.size(26.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = code,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = fg
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PredictionBreakdownPanel(
    prediction: MatchPrediction,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ObsidianBg.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, SlateOutline)
    ) {
        if (!prediction.sufficientData) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Prédiction bloquée",
                    tint = CrimsonSoft,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Prédiction bloquée par sécurité",
                        style = MaterialTheme.typography.titleSmall,
                        color = CrimsonSoft
                    )
                    Text(
                        text = prediction.reason.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            return@Surface
        }

        val probs = prediction.probabilities1X2 ?: return@Surface
        val goals = prediction.goalsMarket ?: return@Surface
        val exact = prediction.exactScore ?: return@Surface
        val ht = prediction.halfTimePrediction
        val hh = prediction.highestHalfPrediction
        val predictedOutcome = prediction.predicted1X2 ?: PredictionOutcome.DRAW

        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1X2 Probabilities Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProbTile(
                    label = "1 (Dom.)",
                    pct = formatPct(probs.home),
                    highlighted = predictedOutcome == PredictionOutcome.HOME,
                    accent = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                ProbTile(
                    label = "X (Nul)",
                    pct = formatPct(probs.draw),
                    highlighted = predictedOutcome == PredictionOutcome.DRAW,
                    accent = CyanAccent,
                    modifier = Modifier.weight(1f)
                )
                ProbTile(
                    label = "2 (Ext.)",
                    pct = formatPct(probs.away),
                    highlighted = predictedOutcome == PredictionOutcome.AWAY,
                    accent = VioletAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            ProbabilityDistributionBar(
                homePct = probs.home,
                drawPct = probs.draw,
                awayPct = probs.away
            )

            // Exact Score + Over/Under chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PredictionChip(
                    text = "Score exact : ${exact.predicted} (${formatPct(exact.probability)})",
                    bg = VioletContainer,
                    border = VioletAccent.copy(alpha = 0.5f),
                    fg = VioletAccent
                )
                PredictionChip(
                    text = "O1.5 : ${formatPct(goals.over15Prob)}",
                    bg = if (goals.predictedOver15) EmeraldContainer else SlateCardElevated,
                    border = if (goals.predictedOver15) EmeraldPrimary.copy(alpha = 0.5f) else SlateOutline,
                    fg = if (goals.predictedOver15) EmeraldSoft else TextSecondary
                )
                PredictionChip(
                    text = "O2.5 : ${formatPct(goals.over25Prob)}",
                    bg = if (goals.predictedOver25) EmeraldContainer else SlateCardElevated,
                    border = if (goals.predictedOver25) EmeraldPrimary.copy(alpha = 0.5f) else SlateOutline,
                    fg = if (goals.predictedOver25) EmeraldSoft else TextSecondary
                )
                PredictionChip(
                    text = "U2.5 : ${formatPct(goals.under25Prob)}",
                    bg = if (goals.predictedUnder25) CyanContainer else SlateCardElevated,
                    border = if (goals.predictedUnder25) CyanAccent.copy(alpha = 0.5f) else SlateOutline,
                    fg = if (goals.predictedUnder25) CyanAccent else TextSecondary
                )
            }

            // Half-time predictions
            if (ht?.available == true && ht.firstHalf != null && ht.secondHalf != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HalfBreakdownBox(
                        title = "1ère Mi-temps",
                        predictedTotal = ht.firstHalf.predictedTotal,
                        expectedTotal = ht.firstHalf.expectedTotal,
                        over05 = ht.firstHalf.over05Prob,
                        over15 = ht.firstHalf.over15Prob,
                        modifier = Modifier.weight(1f)
                    )
                    HalfBreakdownBox(
                        title = "2ème Mi-temps",
                        predictedTotal = ht.secondHalf.predictedTotal,
                        expectedTotal = ht.secondHalf.expectedTotal,
                        over05 = ht.secondHalf.over05Prob,
                        over15 = ht.secondHalf.over15Prob,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (hh?.available == true && hh.predicted != null && hh.probabilities != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CyanContainer,
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = CyanAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Mi-temps la plus prolifique : ${hh.predicted.frenchLabel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CyanAccent
                                )
                            }
                            Text(
                                text = "1MT : ${formatPct(hh.probabilities.firstHalf)} • 2MT : ${formatPct(hh.probabilities.secondHalf)} • Égal : ${formatPct(hh.probabilities.equal)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "Données 1ère / 2ème mi-temps absentes de l'API — aucune estimation inventée.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }

            // Top 5 exact scores & sample sizes
            val topLine = exact.topScores.joinToString(" • ") { "${it.score} (${formatPct(it.probability)})" }
            Text(
                text = "Top scores : $topLine",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            prediction.sampleSizes?.let { s ->
                Text(
                    text = "Base réelle : ${s.homeMatches} matchs (Dom.) / ${s.awayMatches} matchs (Ext.) • xG : ${prediction.expectedGoalsFT?.home ?: 0.0} - ${prediction.expectedGoalsFT?.away ?: 0.0}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun ProbTile(
    label: String,
    pct: String,
    highlighted: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) accent.copy(alpha = 0.16f) else SlateCard,
        border = BorderStroke(1.dp, if (highlighted) accent.copy(alpha = 0.7f) else SlateOutline)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlighted) accent else TextSecondary,
                maxLines = 1
            )
            Text(
                text = pct,
                style = MonoScoreStyle,
                color = if (highlighted) TextPrimary else TextSecondary
            )
        }
    }
}

@Composable
private fun HalfBreakdownBox(
    title: String,
    predictedTotal: Int,
    expectedTotal: Double,
    over05: Double,
    over15: Double,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, SlateOutline)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "$predictedTotal buts",
                    style = MonoScoreStyle,
                    color = EmeraldSoft
                )
                Text(
                    text = "(esp. $expectedTotal)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Text(
                text = "O0.5 : ${formatPct(over05)} • O1.5 : ${formatPct(over15)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

@Composable
fun PredictionChip(
    text: String,
    bg: Color,
    border: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, SlateOutline)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = EmeraldContainer,
                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.SportsSoccer,
                    contentDescription = null,
                    tint = EmeraldSoft,
                    modifier = Modifier
                        .padding(14.dp)
                        .size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                androidx.compose.material3.Button(
                    onClick = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("empty_primary_action")
                ) {
                    Text(actionLabel)
                }
            }
            if (secondaryLabel != null && onSecondary != null) {
                androidx.compose.material3.OutlinedButton(
                    onClick = onSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("empty_secondary_action")
                ) {
                    Text(secondaryLabel)
                }
            }
        }
    }
}
