package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.WeeklyActivityPoint
import com.example.ui.components.ColorfulBarsChartIcon
import com.example.ui.components.LevelXpHeaderCard
import com.example.ui.components.TonnyMiniAvatar
import com.example.ui.theme.TonnyAmber
import com.example.ui.theme.TonnyAmberBright
import com.example.ui.theme.TonnyAmberSoft
import com.example.ui.theme.TonnyBg
import com.example.ui.theme.TonnyBgGradientTop
import com.example.ui.theme.TonnyBorder
import com.example.ui.theme.TonnyCyan
import com.example.ui.theme.TonnyCyanBright
import com.example.ui.theme.TonnyCyanSoft
import com.example.ui.theme.TonnyEmerald
import com.example.ui.theme.TonnyEmeraldBorder
import com.example.ui.theme.TonnyEmeraldBright
import com.example.ui.theme.TonnyEmeraldCardBg
import com.example.ui.theme.TonnyEmeraldSoft
import com.example.ui.theme.TonnyPurpleBorder
import com.example.ui.theme.TonnyPurpleBright
import com.example.ui.theme.TonnyPurpleCardBg
import com.example.ui.theme.TonnyPurpleSoft
import com.example.ui.theme.TonnySurface
import com.example.ui.theme.TonnySurfaceHighlight
import com.example.ui.theme.TonnyTextMuted
import com.example.ui.theme.TonnyTextPrimary
import com.example.ui.theme.TonnyTextSecondary
import com.example.ui.viewmodel.TonnyPlannerUiState

@Composable
fun ProgressScreen(
    uiState: TonnyPlannerUiState,
    modifier: Modifier = Modifier
) {
    val metrics = uiState.metrics
    val habitPct = if (metrics.totalHabits == 0) 0 else (metrics.completedHabits * 100 / metrics.totalHabits)
    val focusedHours = metrics.focusedMinutesTotal / 60
    val focusedMins = metrics.focusedMinutesTotal % 60
    val focusedFormatted = if (focusedHours > 0) "${focusedHours}h ${focusedMins}m" else "${focusedMins}m"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(TonnyBgGradientTop, TonnyBg, TonnyBg)
                )
            )
            .testTag("progress_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header (NO streak badge! Replaced by XP Matutina x1.5 pill per user choice)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ColorfulBarsChartIcon(size = 38.dp)
                    Column {
                        Text(
                            text = "Progreso y Estadísticas",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TonnyTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Mira tu avance sin presiones ni rachas",
                            style = MaterialTheme.typography.bodySmall,
                            color = TonnyTextSecondary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = TonnyAmberSoft,
                    border = BorderStroke(1.dp, TonnyAmber.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = null,
                            tint = TonnyAmberBright,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "x1.5 AM",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = TonnyAmberBright
                        )
                    }
                }
            }
        }

        // 3-Column KPI Summary Row matching screenshot layout (NO streaks!)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TopKpiCard(
                    icon = Icons.Rounded.Check,
                    iconBg = TonnyEmeraldSoft,
                    iconTint = TonnyEmeraldBright,
                    cardBg = TonnyEmeraldCardBg,
                    cardBorder = TonnyEmeraldBorder.copy(alpha = 0.7f),
                    value = "$habitPct%",
                    label = "Hábitos\ncompletados",
                    footnote = "${metrics.completedHabits}/${metrics.totalHabits} hechos",
                    footnoteColor = TonnyEmeraldBright,
                    modifier = Modifier.weight(1f)
                )

                TopKpiCard(
                    icon = Icons.Rounded.Schedule,
                    iconBg = TonnyCyanSoft,
                    iconTint = TonnyCyanBright,
                    cardBg = TonnySurface,
                    cardBorder = TonnyBorder,
                    value = focusedFormatted,
                    label = "Tiempo\nenfocado",
                    footnote = "Esta semana",
                    footnoteColor = TonnyTextSecondary,
                    modifier = Modifier.weight(1f)
                )

                // Replaces Racha card with XP matutina x1.5 (confirmed by user)
                TopKpiCard(
                    icon = Icons.Rounded.Bolt,
                    iconBg = TonnyPurpleSoft,
                    iconTint = TonnyPurpleBright,
                    cardBg = TonnyPurpleCardBg,
                    cardBorder = TonnyPurpleBorder,
                    value = "${metrics.morningXpTotal} XP",
                    label = "XP matutina\nx1.5",
                    footnote = "${metrics.morningCompletionsCount} antes 12:00",
                    footnoteColor = TonnyPurpleBright,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Level & XP Bar Card
        item {
            LevelXpHeaderCard(
                gamification = uiState.gamification,
                morningBonusEnabled = uiState.userProfile.preferences.morningBonusTipsEnabled
            )
        }

        // "¡Tonny dice: ...!" Banner
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = TonnySurface,
                border = BorderStroke(1.dp, TonnyBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TonnyMiniAvatar(state = uiState.gamification.tonnyState, size = 44.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = TonnyAmberBright,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "¡Tonny dice:",
                                style = MaterialTheme.typography.labelLarge,
                                color = TonnyAmberBright
                            )
                        }
                        Text(
                            text = uiState.gamification.tonnyMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TonnyTextPrimary
                        )
                    }
                }
            }
        }

        // Actividad Semanal Smooth Area Line Chart matching reference screenshot
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = TonnySurface,
                border = BorderStroke(1.dp, TonnyBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(TonnyCyanSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                    contentDescription = null,
                                    tint = TonnyCyanBright,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Actividad semanal",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TonnyTextPrimary
                                )
                                Text(
                                    text = "¿Cómo fue tu semana?",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TonnyTextSecondary
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = TonnyCyanSoft,
                            border = BorderStroke(1.dp, TonnyCyan.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "${metrics.completedItems} / ${metrics.totalItems} ítems",
                                style = MaterialTheme.typography.labelSmall,
                                color = TonnyCyanBright,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    WeeklyActivityAreaChart(
                        points = metrics.weeklyActivity,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(155.dp)
                    )
                }
            }
        }

        // Bottom 2-column Tareas & Hábitos Progress Cards matching screenshot
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BottomSplitMetricCard(
                    icon = Icons.Rounded.TaskAlt,
                    iconTint = TonnyAmberBright,
                    title = "Tareas",
                    completed = metrics.completedTasks,
                    total = metrics.totalTasks,
                    subtitle = "Completadas",
                    barColor = TonnyAmber,
                    modifier = Modifier.weight(1f)
                )
                BottomSplitMetricCard(
                    icon = Icons.Rounded.Repeat,
                    iconTint = TonnyEmeraldBright,
                    title = "Hábitos",
                    completed = metrics.completedHabits,
                    total = metrics.totalHabits,
                    subtitle = "Completados",
                    barColor = TonnyEmerald,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Subtle XP breakdown row (x1.5 Morning vs x1.0 Base)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = TonnySurface,
                border = BorderStroke(1.dp, TonnyBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "XP Matutina (antes 12:00)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TonnyTextSecondary
                        )
                        Text(
                            text = "${metrics.morningXpTotal} XP · x1.5",
                            style = MaterialTheme.typography.titleSmall,
                            color = TonnyPurpleBright
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "XP Base (desde 12:00)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TonnyTextSecondary
                        )
                        Text(
                            text = "${metrics.baseXpTotal} XP · x1.0",
                            style = MaterialTheme.typography.titleSmall,
                            color = TonnyAmberBright
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(10.dp)) }
    }
}

@Composable
private fun TopKpiCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    cardBg: Color,
    cardBorder: Color,
    value: String,
    label: String,
    footnote: String,
    footnoteColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TonnyTextPrimary,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TonnyTextSecondary,
                maxLines = 2
            )
            Text(
                text = footnote,
                style = MaterialTheme.typography.labelSmall,
                color = footnoteColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WeeklyActivityAreaChart(
    points: List<WeeklyActivityPoint>,
    modifier: Modifier = Modifier
) {
    val safePoints = if (points.size >= 2) points else listOf(
        WeeklyActivityPoint("Lun", "", 1),
        WeeklyActivityPoint("Mar", "", 2),
        WeeklyActivityPoint("Mié", "", 3),
        WeeklyActivityPoint("Jue", "", 2),
        WeeklyActivityPoint("Vie", "", 2),
        WeeklyActivityPoint("Sáb", "", 4),
        WeeklyActivityPoint("Dom", "", 3)
    )
    val maxVal = (safePoints.maxOfOrNull { it.completedCount } ?: 1).coerceAtLeast(3)

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            val w = size.width
            val h = size.height
            val stepX = w / (safePoints.size - 1).coerceAtLeast(1)

            val coords = safePoints.mapIndexed { idx, pt ->
                val x = idx * stepX
                val ratio = pt.completedCount.toFloat() / maxVal.toFloat()
                val y = h - (ratio * (h * 0.78f)) - h * 0.08f
                Offset(x, y)
            }

            // Vertical dashed grid lines
            coords.forEach { pt ->
                drawLine(
                    color = Color(0xFF28485C),
                    start = Offset(pt.x, 0f),
                    end = Offset(pt.x, h),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )
            }

            // Smooth cubic Bezier path
            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 0 until coords.lastIndex) {
                    val p0 = coords[i]
                    val p1 = coords[i + 1]
                    val midX = (p0.x + p1.x) / 2f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }

            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, h)
                lineTo(coords.first().x, h)
                close()
            }

            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        TonnyCyan.copy(alpha = 0.34f),
                        TonnyCyan.copy(alpha = 0.02f)
                    )
                )
            )

            drawPath(
                path = linePath,
                color = TonnyCyanBright,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            // Glowing circular nodes
            coords.forEach { pt ->
                drawCircle(
                    color = TonnyCyan.copy(alpha = 0.28f),
                    radius = 10.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = TonnyCyanBright,
                    radius = 5.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = Color(0xFFDFF4FF),
                    radius = 2.2.dp.toPx(),
                    center = pt
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            safePoints.forEach { pt ->
                Text(
                    text = pt.dayShort,
                    style = MaterialTheme.typography.labelSmall,
                    color = TonnyTextMuted
                )
            }
        }
    }
}

@Composable
private fun BottomSplitMetricCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    completed: Int,
    total: Int,
    subtitle: String,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val progress = if (total == 0) 0f else (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = TonnySurface,
        border = BorderStroke(1.dp, TonnyBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(18.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, color = TonnyTextPrimary)
            }
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "$completed / $total",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TonnyTextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TonnyTextSecondary
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = barColor,
                trackColor = TonnySurfaceHighlight,
                strokeCap = StrokeCap.Round
            )
        }
    }
}
