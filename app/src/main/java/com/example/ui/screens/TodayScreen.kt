package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.TaskOrHabit
import com.example.model.TonnyState
import com.example.ui.components.ColorfulCalendarIcon
import com.example.ui.components.HorizontalDateStrip
import com.example.ui.components.InboxTrayIcon
import com.example.ui.components.LevelXpHeaderCard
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
                top = 14.dp,
                bottom = 92.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with Inbox tray icon
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InboxTrayIcon(size = 40.dp)
                    Column {
                        Text(
                            text = "Bandeja de entrada",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TonnyTextPrimary
                        )
                        Text(
                            text = DateTimeUtils.formatReadableDate(uiState.selectedDate),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TonnyTextSecondary
                        )
                    }
                }
            }

            // Level & XP card
            item {
                LevelXpHeaderCard(
                    gamification = uiState.gamification,
                    morningBonusEnabled = morningBonusEnabled
                )
            }

            // Month & horizontal date strip card with green "Hoy >" link to Calendar
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = TonnySurface,
                    border = BorderStroke(1.dp, TonnyBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ColorfulCalendarIcon(size = 22.dp)
                                Text(
                                    text = DateTimeUtils.formatMonthYear(uiState.selectedDate),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TonnyTextPrimary
                                )
                            }

                            Surface(
                                onClick = onNavigateToCalendar,
                                modifier = Modifier.testTag("selected_date_hoy_calendar_link"),
                                shape = RoundedCornerShape(999.dp),
                                color = TonnyEmeraldSoft,
                                border = BorderStroke(1.dp, TonnyEmerald.copy(alpha = 0.55f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        tint = TonnyEmeraldBright,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Hoy",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TonnyEmeraldBright
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Ir a Calendario",
                                        tint = TonnyEmeraldBright,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDateStrip(
                            days = dateStrip,
                            selectedDate = uiState.selectedDate,
                            onSelectDate = onSelectDate
                        )
                    }
                }
            }

            // "Bloque en curso" active focus card (or ready-to-start block card)
            val activeSession = uiState.focusSession
            if (activeSession != null) {
                item {
                    ActiveFocusBlockCard(
                        session = activeSession,
                        onOpenFullFocus = { onFocusItem(activeSession.task) },
                        onCancel = onCancelFocusBlock,
                        onComplete = onCompleteFocusBlock
                    )
                }
            } else if (suggestedFocusTask != null) {
                item {
                    SuggestedFocusBlockCard(
                        task = suggestedFocusTask,
                        onStartFocus = { onFocusItem(suggestedFocusTask) }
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
private fun ActiveFocusBlockCard(
    session: FocusSessionState,
    onOpenFullFocus: () -> Unit,
    onCancel: () -> Unit,
    onComplete: () -> Unit
) {
    val totalSeconds = (session.presetMinutes * 60).coerceAtLeast(1)
    val elapsedFraction = (1f - session.remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val mins = session.remainingSeconds / 60
    val secs = session.remainingSeconds % 60
    val clockText = String.format(Locale.US, "%02d:%02d", mins, secs)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_focus_block_card")
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenFullFocus),
        shape = RoundedCornerShape(20.dp),
        color = TonnySurfaceElevated,
        border = BorderStroke(1.dp, TonnyCyan.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF143144), Color(0xFF102432))
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(TonnySurfaceHighlight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LaptopMac,
                        contentDescription = null,
                        tint = Color(0xFFD5E6F2),
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bloque en curso",
                        style = MaterialTheme.typography.bodySmall,
                        color = TonnyTextSecondary
                    )
                    Text(
                        text = session.task.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TonnyTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = TonnyAmberBright,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onCancel,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("active_block_cancel"),
                    shape = RoundedCornerShape(12.dp),
                    color = TonnySurfaceHighlight
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancelar bloque en curso",
                            tint = TonnyTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = null,
                        tint = TonnyCyanBright,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = clockText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TonnyCyanBright
                    )
                }

                Surface(
                    onClick = onComplete,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("active_block_complete"),
                    shape = RoundedCornerShape(12.dp),
                    color = TonnySurfaceHighlight,
                    border = BorderStroke(1.dp, TonnyCyan.copy(alpha = 0.5f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Completar bloque en curso",
                            tint = TonnyTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { if (elapsedFraction == 0f) 0.42f else elapsedFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = TonnyCyan,
                trackColor = TonnySurfaceHighlight,
                strokeCap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun SuggestedFocusBlockCard(
    task: TaskOrHabit,
    onStartFocus: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("suggested_focus_block_card")
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onStartFocus),
        shape = RoundedCornerShape(20.dp),
        color = TonnySurfaceElevated,
        border = BorderStroke(1.dp, TonnyBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF142E40), Color(0xFF10222E))
                    )
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(TonnySurfaceHighlight),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LaptopMac,
                    contentDescription = null,
                    tint = TonnyCyanBright,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Siguiente bloque sugerido",
                    style = MaterialTheme.typography.labelSmall,
                    color = TonnyTextSecondary
                )
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TonnyTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                onClick = onStartFocus,
                shape = RoundedCornerShape(12.dp),
                color = TonnyCyan
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("Foco", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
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
