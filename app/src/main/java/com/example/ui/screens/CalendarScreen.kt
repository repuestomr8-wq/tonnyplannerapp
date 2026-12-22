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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.TaskOrHabit
import com.example.ui.components.ColorfulCalendarIcon
import com.example.ui.components.PlannerItemCard
import com.example.ui.components.TaskActionsBottomSheet
import com.example.ui.theme.TonnyAmber
import com.example.ui.theme.TonnyAmberBright
import com.example.ui.theme.TonnyBg
import com.example.ui.theme.TonnyBgGradientTop
import com.example.ui.theme.TonnyBorder
import com.example.ui.theme.TonnyCyan
import com.example.ui.theme.TonnyCyanBright
import com.example.ui.theme.TonnySurface
import com.example.ui.theme.TonnySurfaceElevated
import com.example.ui.theme.TonnyTextMuted
import com.example.ui.theme.TonnyTextPrimary
import com.example.ui.theme.TonnyTextSecondary
import com.example.ui.viewmodel.TonnyPlannerUiState
import com.example.utils.DateTimeUtils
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

    // Función interna para abrir la hoja de acciones de tarea
    fun onOpenTaskActions(task: TaskOrHabit) {
        // Abrimos el TaskActionsBottomSheet modal
        // Usamos rememberModalBottomSheetState para controlar el estado
        rememberModalBottomSheetState(state = ModalBottomSheetValue.Normal) { }
        // En una implementación completa pasaría el task through ViewModel
        // Por ahora, solo marcamos para abrir el sheet al hacer click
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
                            .fillMaxWidth()
                            .width(54.dp)
                            .padding(top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = hourDisplay,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hourItems.isNotEmpty()) TonnyTextPrimary else TonnyTextMuted
                        )
                        // Dashed vertical connector line
                        Box(
                            modifier = Modifier
                                .height((hourItems.size * 40.dp).coerceAtLeast(40.dp))
                                .background(
                                    Color(0xFF2B4A5F)
                                        .copy(alpha = 0.55f)
                                )
                        )
                    }

                    // --- Center: task title (only, no extra metadata) ---
                    Column(
                        modifier = Modifier.weight(1f)
                            .verticalArrangement(Arrangement.SpaceBetween)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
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
                                        // Small secondary line with hour/repeat info
                                        Text(
                                            text = "${scheduled.startTime ?? ""} ${scheduled.repeatText ?: ""}".trim(),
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
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (hourItems.isNotEmpty() && hourItems.first().completed) TonnyEmerald else Color.Transparent)
                            .border(BorderStroke(2.dp, if (hourItems.isNotEmpty() && hourItems.first().completed) TonnyEmerald else TonnyBorder))
                            .clickable {
                                // Toggle direct completion on circle click
                                if (hourItems.isNotEmpty()) {
                                    onToggleItem(hourItems.first())
                                }
                            }
                    ) {
                        Icon(
                            imageVector = if (hourItems.isNotEmpty() && hourItems.first().completed) Icons.Rounded.Check else Icons.Rounded.TaskAlt,
                            contentDescription = null,
                            tint = if (hourItems.isNotEmpty() && hourItems.first().completed) Color.White else TonnyTextSecondary,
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
}

// Bottom sheet de acciones para tarea seleccionada en el calendario
@Composable
fun TaskActionsBottomSheet(
    task: TaskOrHabit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onFinish: () -> Unit,
    onEdit: (TaskOrHabit) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { sheetState.hide() },
        sheetState = sheetState,
        containerColor = TonnySurface,
        contentColor = TonnyTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.SpacedBy(16.dp)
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
                    modifier = Modifier.fillMaxWidth()
                        .horizontalArrangement(Arrangement.SpaceBetween)
                        .verticalAlignment(Alignment.CenterVertically)
                ) {
                    // Ícono circular de la tarea (avatar simplificado)
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(TonnyCyan)
                    ) {
                        Icon(
                            imageVector = if (task.type == com.example.model.ItemType.HABIT) Icons.Rounded.Repeat else Icons.Rounded.TaskAlt,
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
                            text = "${task.startTime ?? "Sin hora"} ${task.repeatText ?: ""}".trim(),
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
                modifier = Modifier.fillMaxWidth()
                    .horizontalArrangement(Arrangement.SpaceEvenly),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Botón Eliminar
                OutlinedButton(
                    onClick = {
                        onDelete()
                        sheetState.hide()
                    },
                    modifier = Modifier.width(80.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedButtonDefaults.outlinedButtonColors(
                        containerColor = TonnySurface,
                        strokeColor = TonnyEmerald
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
                        sheetState.hide()
                    },
                    modifier = Modifier.width(80.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedButtonDefaults.outlinedButtonColors(
                        containerColor = TonnySurface,
                        strokeColor = TonnyCyan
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
                        sheetState.hide()
                    },
                    modifier = Modifier.width(80.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedButtonDefaults.outlinedButtonColors(
                        containerColor = TonnySurface,
                        strokeColor = TonnyEmeraldBright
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
                    sheetState.hide()
                },
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedButtonDefaults.outlinedButtonColors(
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
