package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.TimelinePoint
import com.example.ui.theme.AmberDemo
import com.example.ui.theme.BlueAction
import com.example.ui.theme.CrimsonLoss
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.RoseChart
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateOutlineSubtle
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletAccent

@Composable
fun ProbabilityDistributionBar(
    homePct: Double,
    drawPct: Double,
    awayPct: Double,
    modifier: Modifier = Modifier
) {
    val total = (homePct + drawPct + awayPct).takeIf { it > 0.0 } ?: 100.0
    val hFrac = (homePct / total).toFloat().coerceIn(0f, 1f)
    val dFrac = (drawPct / total).toFloat().coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(999.dp))
    ) {
        val w = size.width
        val h = size.height
        val hWidth = w * hFrac
        val dWidth = w * dFrac
        val aWidth = (w - hWidth - dWidth).coerceAtLeast(0f)

        drawRect(color = EmeraldPrimary, topLeft = Offset.Zero, size = Size(hWidth, h))
        drawRect(color = CyanAccent, topLeft = Offset(hWidth, 0f), size = Size(dWidth, h))
        drawRect(color = VioletAccent, topLeft = Offset(hWidth + dWidth, 0f), size = Size(aWidth, h))
    }
}

data class BarChartDatum(
    val label: String,
    val valuePct: Double,
    val color: Color
)

@Composable
fun MarketAccuracyBarChart(
    items: List<BarChartDatum>,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .padding(horizontal = 4.dp)
        ) {
            val w = size.width
            val h = size.height
            val bottomPad = 6.dp.toPx()
            val topPad = 14.dp.toPx()
            val chartH = h - bottomPad - topPad

            // Horizontal reference lines (0, 25, 50, 75, 100%)
            for (step in 0..4) {
                val y = topPad + chartH * (1f - step / 4f)
                drawLine(
                    color = SlateOutlineSubtle,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (items.isEmpty()) return@Canvas
            val slotW = w / items.size
            val barW = (slotW * 0.56f).coerceAtLeast(10.dp.toPx())

            items.forEachIndexed { idx, datum ->
                val clamped = (datum.valuePct / 100.0).coerceIn(0.0, 1.0).toFloat()
                val barH = (chartH * clamped).coerceAtLeast(if (datum.valuePct > 0) 4.dp.toPx() else 2.dp.toPx())
                val left = idx * slotW + (slotW - barW) / 2f
                val top = topPad + chartH - barH

                // Track background
                drawRoundRect(
                    color = SlateOutline.copy(alpha = 0.25f),
                    topLeft = Offset(left, topPad),
                    size = Size(barW, chartH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )

                // Value bar
                drawRoundRect(
                    color = datum.color,
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }

        // Labels + percentages under bars
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEach { datum ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${datum.valuePct.toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = datum.color,
                        maxLines = 1
                    )
                    Text(
                        text = datum.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun AccuracyTimelineChart(
    points: List<TimelinePoint>,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(150.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "En attente de prédictions vérifiées pour tracer la courbe.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
        return
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val w = size.width
            val h = size.height
            val padY = 12.dp.toPx()
            val chartH = h - 2 * padY

            for (step in 0..4) {
                val y = padY + chartH * (1f - step / 4f)
                drawLine(
                    color = SlateOutlineSubtle,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val coords = points.mapIndexed { idx, pt ->
                val x = if (points.size == 1) w / 2f else (idx.toFloat() / (points.size - 1)) * w
                val y = padY + chartH * (1f - (pt.accuracy1X2 / 100.0).coerceIn(0.0, 1.0).toFloat())
                Offset(x, y)
            }

            if (coords.size >= 2) {
                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        lineTo(coords[i].x, coords[i].y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, h - padY)
                    lineTo(coords.first().x, h - padY)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(EmeraldPrimary.copy(alpha = 0.35f), Color.Transparent)
                    )
                )
                drawPath(
                    path = linePath,
                    color = EmeraldPrimary,
                    style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            coords.forEach { pt ->
                drawCircle(color = EmeraldPrimary, radius = 4.5.dp.toPx(), center = pt)
                drawCircle(color = Color(0xFF070B14), radius = 2.dp.toPx(), center = pt)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = points.first().label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (points.size > 1) {
                Text(
                    text = points.last().label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

data class ComparisonGroup(
    val category: String,
    val values: List<Double>
)

@Composable
fun TeamHalvesComparisonChart(
    groups: List<ComparisonGroup>,
    seriesLabels: List<String>,
    modifier: Modifier = Modifier
) {
    val palette = listOf(BlueAction, CrimsonLoss, EmeraldPrimary, AmberDemo, RoseChart)
    val maxVal = (groups.flatMap { it.values }.maxOrNull() ?: 1.0).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            seriesLabels.forEachIndexed { idx, name ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(palette[idx % palette.size])
                    )
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
        ) {
            val w = size.width
            val h = size.height
            val padY = 12.dp.toPx()
            val chartH = h - 2 * padY

            for (step in 0..3) {
                val y = padY + chartH * (1f - step / 3f)
                drawLine(
                    color = SlateOutlineSubtle,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (groups.isEmpty()) return@Canvas
            val groupSlot = w / groups.size
            groups.forEachIndexed { gIdx, group ->
                val count = group.values.size.coerceAtLeast(1)
                val groupWidth = groupSlot * 0.7f
                val barGap = 4.dp.toPx()
                val barW = ((groupWidth - barGap * (count - 1)) / count).coerceAtLeast(6.dp.toPx())
                val startX = gIdx * groupSlot + (groupSlot - groupWidth) / 2f

                group.values.forEachIndexed { sIdx, v ->
                    val frac = (v / maxVal).toFloat().coerceIn(0f, 1f)
                    val barH = (chartH * frac).coerceAtLeast(if (v > 0) 4.dp.toPx() else 2.dp.toPx())
                    val left = startX + sIdx * (barW + barGap)
                    val top = padY + chartH - barH

                    drawRoundRect(
                        color = palette[sIdx % palette.size],
                        topLeft = Offset(left, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            groups.forEach { group ->
                Text(
                    text = group.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
