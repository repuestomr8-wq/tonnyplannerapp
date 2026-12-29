package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ItemType
import com.example.model.TaskOrHabit
import com.example.ui.components.ColorfulCalendarIcon
import com.example.ui.components.PlannerItemCard
import com.example.ui.theme.TonnyAmber
import com.example.ui.theme.TonnyAmberBright
import com.example.ui.theme.TonnyBg
import com.example.ui.theme.TonnyBgGradientTop
import com.example.ui.theme.TonnyBorder
import com.example.ui.theme.TonnyCyan
import com.example.ui.theme.TonnyCyanBright
import com.example.ui.theme.TonnyEmerald
import com.example.ui.theme.TonnyEmeraldBright
import com.example.ui.theme.TonnySurface
import com.example.ui.theme.TonnySurfaceElevated
import com.example.ui.theme.TonnyTextMuted
import com.example.ui.theme.TonnyTextPrimary
import com.example.ui.theme.TonnyTextSecondary
import com.example.ui.viewmodel.TonnyPlannerUiState
import com.example.utils.DateTimeUtils
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun CalendarScreen(
    uiState: TonnyPlannerUiState,
    onSelectDate: (String) -> Unit,
    onShiftWeek: (Int) -> Unit,
    onJumpToToday: () -> Unit,
    onToggleItem: (TaskOrHabit) -> Unit,
    onEditItem: (TaskOrHabit) -> Unit,
    onFocusItem: (TaskOrHabit) -> Unit,
    onDeleteItem: (TaskOrHabit) -> Unit,
    onAddItemAtTime: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val todayIso = DateTimeUtils.todayIso()
    val weekDays = remember(uiState.calendarWeekAnchor, todayIso) {
        DateTimeUtils.getWeekDays(uiState.calendarWeekAnchor, todayIso)
    }

    val use24h = uiState.userProfile.preferences.use24HourFormat
    val dayItems = uiState.selectedDateItems
    val unscheduledItems = dayItems.filter { DateTimeUtils.parseHourOfDay(it.startTime) == null }
    val itemsByHour = remember(dayItems) {
        dayItems.mapNotNull { item ->
            val hour = DateTimeUtils.parseHourOfDay(item.startTime)
            if (hour != null) hour to item else null
        }.groupBy({ it.first }, { it.second })
    }
    val timelineHours = remember { (6..23).toList() }
    var actionTask by remember { mutableStateOf<TaskOrHabit?>(null) }

    // Función interna para abrir la hoja de acciones de tarea
    fun onOpenTaskActions(task: TaskOrHabit) {
        actionTask = task
    }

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
                .testTag("calendar_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header matching reference screenshot
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ColorfulCalendarIcon(size = 38.dp)
                        Column {
                            Text(
                                text = "Calendario",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TonnyTextPrimary
                            )
                            Text(
                                text = DateTimeUtils.formatMonthYear(uiState.calendarWeekAnchor),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TonnyTextSecondary
                            )
                        }
                    }

                    Surface(
                        onClick = onJumpToToday,
                        modifier = Modifier.testTag("calendar_today_chip"),
                        shape = RoundedCornerShape(999.dp),
                        color = TonnySurfaceElevated,
                        border = BorderStroke(1.dp, TonnyBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = TonnyAmberBright,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Hoy",
                                style = MaterialTheme.typography.labelLarge,
                                color = TonnyTextPrimary
                            )
                        }
                    }
                }
            }

            // Circular weekly day selector with amber indicator dots
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    weekDays.forEach { day ->
                        val isSelected = day.isoDate == uiState.selectedDate
                        val hasItems = uiState.allItems.any { it.scheduledDate == day.isoDate }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calendar_day_${day.isoDate}")
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectDate(day.isoDate) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = day.dayShort.lowercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) TonnyTextPrimary else TonnyTextSecondary
                            )
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isSelected -> TonnyCyan
                                            day.isToday -> TonnySurfaceElevated
                                            else -> Color(0xFF172B38)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = day.dayNumber,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else TonnyTextPrimary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            !hasItems -> Color.Transparent
                                            isSelected -> TonnyAmberBright
                                            else -> TonnyAmber.copy(alpha = 0.85f)
                                        }
                                    )
                            )
                        }
                    }
                }
            }

            if (unscheduledItems.isNotEmpty()) {
                item {
                    Text(
                        text = "SIN HORA FIJA",
                        style = MaterialTheme.typography.labelMedium,
                        color = TonnyTextMuted
                    )
                }
                items(unscheduledItems, key = { "unsched-${it.id}" }) { item ->
                    PlannerItemCard(
                        item = item,
                        use24HourFormat = use24h,
                        onToggle = { onToggleItem(item) },
                        onEditClick = { onEditItem(item) },
                        onFocusClick = { onFocusItem(item) },
                        onDeleteClick = { onDeleteItem(item) },
                        useEmeraldFilledWhenCompleted = true
                    )
                }
            }

            // Timeline header row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LÍNEA DE TIEMPO",
                        style = MaterialTheme.typography.labelMedium,
                        color = TonnyTextSecondary
                    )
                    Text(
                        text = "${dayItems.size} elementos en el día",
                        style = MaterialTheme.typography.bodySmall,
                        color = TonnyTextSecondary
                    )
                }
            }

            items(timelineHours, key = { "hour-$it" }) { hour ->
                val hour24 = String.format(Locale.US, "%02d:00", hour)
                val hourDisplay = DateTimeUtils.formatDisplayTime(hour24, use24h)
                val hourItems = itemsByHour[hour].orEmpty()

                // Vertical timeline row: hour left | task entries center-right | completed circle right
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // --- Left: small hour + vertical dashed connector ---
                    Column(
                        modifier = Modifier
                            .width(54.dp)
                            .padding(top = 4.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = hourDisplay,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hourItems.isNotEmpty()) TonnyTextPrimary else TonnyTextMuted
                        )
                        // Dashed vertical connector line
                        Box(
                            modifier = Modifier
                                .height(((hourItems.size * 40).coerceAtLeast(40)).dp)
                                .background(
                                    Color(0xFF2B4A5F)
                                        .copy(alpha = 0.55f)
                                )
                        )
                    }

                    // --- Center: task title (only, no extra metadata) ---
                    Column(
                        modifier = Modifier.weight(1f)
                            .padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.Start
                    ) {
                        if (hourItems.isNotEmpty()) {
                            hourItems.forEach { scheduled ->
                                // Task body that opens actions sheet on tap (not the circle)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                        .clickable {
                                            // Open actions bottom sheet for this scheduled task
                                            onOpenTaskActions(scheduled)
                                        }
                                        .background(
                                            TonnySurface.copy(alpha = 0.3f)
                                        )
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        // Title above, secondary info below
                                        Text(
                                            text = scheduled.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TonnyTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        // Small secondary line with hour info
                                        Text(
                                            text = scheduled.startTime ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TonnyTextSecondary
                                        )
                                    }
                                }
                            }
                        } else {
                            // Empty slot: "Disponible" with + icon
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(60.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(TonnySurface.copy(alpha = 0.55f))
                                    .clickable { onAddItemAtTime(hour24) }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize()
                                        .padding(vertical = 8.dp),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "Disponible",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TonnyTextMuted
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Programar a las $hourDisplay",
                                        tint = TonnyTextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // --- Right: completed toggle circle ---
                    val isFirstCompleted = hourItems.isNotEmpty() && hourItems.first().completed
                    Box(
                        modifier = Modifier
                            .padding(start = 4.dp, end = 4.dp, top = 4.dp)
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (isFirstCompleted) TonnyEmerald else Color.Transparent)
                            .border(
                                width = 2.dp,
                                color = if (isFirstCompleted) TonnyEmerald else TonnyBorder,
                                shape = CircleShape
                            )
                            .clickable {
                                // Toggle direct completion on circle click
                                if (hourItems.isNotEmpty()) {
                                    onToggleItem(hourItems.first())
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFirstCompleted) Icons.Rounded.Check else Icons.Rounded.TaskAlt,
                            contentDescription = null,
                            tint = if (isFirstCompleted) Color.White else TonnyTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { onAddItemAtTime(null) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp)
                .size(58.dp)
                .testTag("calendar_add_button"),
            shape = CircleShape,
            containerColor = TonnyCyan,
            contentColor = Color.White,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Agregar al calendario",
                modifier = Modifier.size(28.dp)
            )
        }
    }

    actionTask?.let { task ->
        TaskActionsBottomSheet(
            task = task,
            onDelete = {
                onDeleteItem(task)
                actionTask = null
            },
            onDuplicate = { actionTask = null },
            onFinish = {
                onToggleItem(task)
                actionTask = null
            },
            onEdit = { selected ->
                onEditItem(selected)
                actionTask = null
            },
            onDismiss = { actionTask = null }
        )
    }
}

// Bottom sheet de acciones para tarea seleccionada en el calendario
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskActionsBottomSheet(
    task: TaskOrHabit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onFinish: () -> Unit,
    onEdit: (TaskOrHabit) -> Unit,
    onDismiss: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = {
            scope.launch {
                sheetState.hide()
                onDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = TonnySurface,
        contentColor = TonnyTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Handle superior centrado
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(TonnySurfaceElevated)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Ícono circular de la tarea (avatar simplificado)
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(TonnyCyan)
                    ) {
                        Icon(
                            imageVector = if (task.type == ItemType.HABIT) Icons.Rounded.Repeat else Icons.Rounded.TaskAlt,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    // Fecha/hora/repetición
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = task.startTime ?: "Sin hora",
                            style = MaterialTheme.typography.bodySmall,
                            color = TonnyTextSecondary
                        )
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TonnyTextPrimary
                            // ,maxLines = 1 // permitimos multi-linea para títulos largos
                        )
                    }
                }
            }

            // Fila de 3 botones: Eliminar, Duplicar, Finalizar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Botón Eliminar
                OutlinedButton(
                    onClick = {
                        onDelete()
                        scope.launch {
                            sheetState.hide()
                            onDismiss()
                        }
                    },
                    modifier = Modifier.width(80.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TonnyEmerald),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = TonnySurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Eliminar tarea",
                        tint = TonnyEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Text("Eliminar", style = MaterialTheme.typography.labelSmall, color = TonnyEmerald)
                }

                // Botón Duplicar
                OutlinedButton(
                    onClick = {
                        onDuplicate()
                        scope.launch {
                            sheetState.hide()
                            onDismiss()
                        }
                    },
                    modifier = Modifier.width(80.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TonnyCyan),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = TonnySurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Duplicar tarea",
                        tint = TonnyCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Text("Duplicar", style = MaterialTheme.typography.labelSmall, color = TonnyCyan)
                }

                // Botón Finalizar
                OutlinedButton(
                    onClick = {
                        onFinish()
                        scope.launch {
                            sheetState.hide()
                            onDismiss()
                        }
                    },
                    modifier = Modifier.width(80.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TonnyEmeraldBright),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = TonnySurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Finalizar tarea",
                        tint = TonnyEmeraldBright,
                        modifier = Modifier.size(20.dp)
                    )
                    Text("Finalizar", style = MaterialTheme.typography.labelSmall, color = TonnyEmeraldBright)
                }
            }

            // Botón principal abajo: Editar tarea
            OutlinedButton(
                onClick = {
                    onEdit(task)
                    scope.launch {
                        sheetState.hide()
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = TonnyCyan,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Create,
                    contentDescription = "Editar tarea",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Text("Editar tarea", fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}
