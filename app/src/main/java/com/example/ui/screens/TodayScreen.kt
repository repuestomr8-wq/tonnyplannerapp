package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GamificationState
import com.example.model.TaskOrHabit
import com.example.model.TonnyState
import com.example.ui.components.HorizontalDateStrip
import com.example.ui.components.PlannerItemCard
import com.example.ui.components.TonnyAvatarImage
import com.example.ui.theme.TonnyAmberBright
import com.example.ui.theme.TonnyBg
import com.example.ui.theme.TonnyBgGradientTop
import com.example.ui.theme.TonnyBorder
import com.example.ui.theme.TonnyCyan
import com.example.ui.theme.TonnyCyanBright
import com.example.ui.theme.TonnyEmerald
import com.example.ui.theme.TonnyEmeraldBright
import com.example.ui.theme.TonnyEmeraldSoft
import com.example.ui.theme.TonnyCyanSoft
import com.example.ui.theme.TonnyPurpleBright
import com.example.ui.theme.TonnySurface
import com.example.ui.theme.TonnySurfaceElevated
import com.example.ui.theme.TonnySurfaceHighlight
import com.example.ui.theme.TonnyTextPrimary
import com.example.ui.theme.TonnyTextSecondary
import com.example.ui.viewmodel.FocusSessionState
import com.example.ui.viewmodel.TonnyPlannerUiState
import com.example.utils.DateTimeUtils
import java.util.Locale

@Composable
fun TodayScreen(
    uiState: TonnyPlannerUiState,
    onSelectDate: (String) -> Unit,
    onNavigateToCalendar: () -> Unit,
    onNavigateToTonny: () -> Unit,
    onToggleItem: (TaskOrHabit) -> Unit,
    onEditItem: (TaskOrHabit) -> Unit,
    onFocusItem: (TaskOrHabit) -> Unit,
    onCompleteFocusBlock: () -> Unit,
    onCancelFocusBlock: () -> Unit,
    onDeleteItem: (TaskOrHabit) -> Unit,
    onOpenCreateSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayIso = DateTimeUtils.todayIso()
    val dateStrip = remember(todayIso) { DateTimeUtils.getHorizontalDateStrip(todayIso) }
    val habits = uiState.selectedDateHabits
    val tasks = uiState.selectedDateTasks
    val use24h = uiState.userProfile.preferences.use24HourFormat
    val morningBonusEnabled = uiState.userProfile.preferences.morningBonusTipsEnabled
    val suggestedFocusTask = tasks.firstOrNull { !it.completed }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(TonnyBgGradientTop, TonnyBg, TonnyBg)
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("today_screen"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 104.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: Título + fecha a la izquierda, indicador Nivel/XP compacto sin borde a la derecha
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = "Bandeja de entrada",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 21.sp,
                                lineHeight = 26.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = TonnyTextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = DateTimeUtils.formatReadableDate(uiState.selectedDate),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TonnyTextSecondary
                        )
                    }

                    CompactLevelXpHeaderIndicator(
                        gamification = uiState.gamification,
                        morningBonusEnabled = morningBonusEnabled,
                        modifier = Modifier.width(108.dp)
                    )
                }
            }

            // Cinta horizontal de días a ancho completo
            item {
                HorizontalDateStrip(
                    days = dateStrip,
                    selectedDate = uiState.selectedDate,
                    onSelectDate = onSelectDate
                )
            }

            // Tarjeta de Foco siempre debajo de la cinta de días a ancho completo
            val activeSession = uiState.focusSession
            if (activeSession != null) {
                item {
                    ActiveFocusBlockCard(
                        session = activeSession,
                        onOpenFullFocus = { onFocusItem(activeSession.task) },
                        onCancel = onCancelFocusBlock,
                        onComplete = onCompleteFocusBlock,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(82.dp)
                    )
                }
            } else if (suggestedFocusTask != null) {
                item {
                    SuggestedFocusBlockCard(
                        task = suggestedFocusTask,
                        onStartFocus = { onFocusItem(suggestedFocusTask) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                    )
                }
            }

            // Empty State
            if (habits.isEmpty() && tasks.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("today_empty_state"),
                        shape = RoundedCornerShape(20.dp),
                        color = TonnySurface,
                        border = BorderStroke(1.dp, TonnyBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TonnyAvatarImage(state = TonnyState.IDLE, size = 88.dp)
                            Text(
                                text = "Día despejado con Tonny",
                                style = MaterialTheme.typography.titleLarge,
                                color = TonnyTextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "No tienes tareas ni hábitos programados para ${DateTimeUtils.formatReadableDate(uiState.selectedDate)}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TonnyTextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenCreateSheet,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("empty_create_manual_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, TonnyBorder)
                                ) {
                                    Icon(Icons.Rounded.Add, null, tint = TonnyTextPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Crear manual", color = TonnyTextPrimary)
                                }

                                Button(
                                    onClick = onNavigateToTonny,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("empty_create_voice_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TonnyCyan,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(Icons.Rounded.Mic, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Hablar a Tonny", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else {
                if (habits.isNotEmpty()) {
                    item {
                        SectionHeaderRow(
                            title = "Hábitos del día",
                            completedCount = habits.count { it.completed },
                            totalCount = habits.size,
                            accentColor = TonnyEmeraldBright
                        )
                    }
                    items(habits, key = { it.id }) { habit ->
                        PlannerItemCard(
                            item = habit,
                            use24HourFormat = use24h,
                            onToggle = { onToggleItem(habit) },
                            onEditClick = { onEditItem(habit) },
                            onFocusClick = { onFocusItem(habit) },
                            onDeleteClick = { onDeleteItem(habit) }
                        )
                    }
                }

                if (tasks.isNotEmpty()) {
                    item {
                        SectionHeaderRow(
                            title = "Tareas",
                            completedCount = tasks.count { it.completed },
                            totalCount = tasks.size,
                            accentColor = TonnyAmberBright
                        )
                    }
                    items(tasks, key = { it.id }) { task ->
                        PlannerItemCard(
                            item = task,
                            use24HourFormat = use24h,
                            onToggle = { onToggleItem(task) },
                            onEditClick = { onEditItem(task) },
                            onFocusClick = { onFocusItem(task) },
                            onDeleteClick = { onDeleteItem(task) }
                        )
                    }
                }
            }
        }

        // Floating circular cyan "+" FAB matching reference screenshots
        FloatingActionButton(
            onClick = onOpenCreateSheet,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp)
                .size(58.dp)
                .testTag("today_add_button"),
            shape = CircleShape,
            containerColor = TonnyCyan,
            contentColor = Color.White,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Crear tarea o hábito",
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun CompactLevelXpHeaderIndicator(
    gamification: com.example.model.GamificationState,
    morningBonusEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val isMorningBonusActive = morningBonusEnabled && DateTimeUtils.isCurrentlyMorning()
    Column(
        modifier = modifier.testTag("compact_level_xp_indicator"),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = Alignment.End
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "NV ${gamification.currentLevel}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = TonnyEmeraldBright,
                    maxLines = 1
                )
                if (isMorningBonusActive) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = "Bonus matutino activo",
                        tint = TonnyAmberBright,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Text(
                text = "${gamification.currentLevelXp}/${gamification.nextLevelXpRequired} XP",
                style = MaterialTheme.typography.labelSmall,
                color = TonnyTextSecondary,
                maxLines = 1
            )
        }

        LinearProgressIndicator(
            progress = { gamification.progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = TonnyCyan,
            trackColor = TonnySurfaceHighlight,
            strokeCap = StrokeCap.Round
        )
    }
}

@Composable
private fun ActiveFocusBlockCard(
    session: FocusSessionState,
    onOpenFullFocus: () -> Unit,
    onCancel: () -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalSeconds = (session.presetMinutes * 60).coerceAtLeast(1)
    val elapsedFraction = (1f - session.remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val mins = session.remainingSeconds / 60
    val secs = session.remainingSeconds % 60
    val clockText = String.format(Locale.US, "%02d:%02d", mins, secs)
    val cornerRadius = 20.dp

    Box(
        modifier = modifier
            .testTag("active_focus_block_card")
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF143144), Color(0xFF102432))
                )
            )
            .clickable(onClick = onOpenFullFocus),
        contentAlignment = Alignment.Center
    ) {
        // Countdown progress drawn along the rounded-rect border
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 3.dp.toPx()
            val half = strokePx / 2f
            val r = (cornerRadius.toPx() - half).coerceAtLeast(0f)
            val rect = RoundRect(
                left = half,
                top = half,
                right = size.width - half,
                bottom = size.height - half,
                cornerRadius = CornerRadius(r, r)
            )
            val fullPath = Path().apply { addRoundRect(rect) }
            drawPath(
                path = fullPath,
                color = TonnySurfaceHighlight,
                style = Stroke(width = strokePx)
            )
            val progressFraction = if (elapsedFraction == 0f) 0.02f else elapsedFraction
            val measure = PathMeasure().apply { setPath(fullPath, false) }
            val progressPath = Path()
            measure.getSegment(0f, measure.length * progressFraction, progressPath, true)
            drawPath(
                path = progressPath,
                color = TonnyCyanBright,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(TonnyCyanSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Timer,
                    contentDescription = "Bloque en curso",
                    tint = TonnyCyanBright,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Foco · $clockText",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TonnyCyanBright,
                    maxLines = 1
                )
                Text(
                    text = session.task.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = TonnyTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(TonnySurfaceHighlight.copy(alpha = 0.8f))
                        .clickable(onClick = onCancel)
                        .testTag("active_block_cancel"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cancelar bloque en curso",
                        tint = TonnyTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(TonnyEmeraldSoft)
                        .clickable(onClick = onComplete)
                        .testTag("active_block_complete"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Completar bloque en curso",
                        tint = TonnyEmeraldBright,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestedFocusBlockCard(
    task: TaskOrHabit,
    onStartFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .testTag("suggested_focus_block_card")
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onStartFocus),
        shape = RoundedCornerShape(18.dp),
        color = TonnySurfaceElevated,
        border = BorderStroke(1.dp, TonnyBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF142E40), Color(0xFF10222E))
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(TonnyCyan),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Iniciar modo foco",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Foco",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TonnyCyanBright,
                    maxLines = 1
                )
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = TonnyTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = TonnyTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    completedCount: Int,
    totalCount: Int,
    accentColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TonnyTextPrimary
        )
        Text(
            text = "$completedCount/$totalCount completados",
            style = MaterialTheme.typography.labelMedium,
            color = accentColor
        )
    }
}