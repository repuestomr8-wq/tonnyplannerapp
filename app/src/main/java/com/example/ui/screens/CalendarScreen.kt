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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = hourDisplay,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (hourItems.isNotEmpty()) TonnyTextPrimary else TonnyTextMuted,
                        modifier = Modifier
                            .width(54.dp)
                            .padding(top = 14.dp)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hourItems.isNotEmpty()) {
                            hourItems.forEach { scheduled ->
                                PlannerItemCard(
                                    item = scheduled,
                                    use24HourFormat = use24h,
                                    onToggle = { onToggleItem(scheduled) },
                                    onEditClick = { onEditItem(scheduled) },
                                    onFocusClick = { onFocusItem(scheduled) },
                                    onDeleteClick = { onDeleteItem(scheduled) },
                                    useEmeraldFilledWhenCompleted = true
                                )
                            }
                        } else {
                            // Dashed "Disponible +" slot matching screenshot
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(TonnySurface.copy(alpha = 0.55f))
                                    .drawBehind {
                                        drawRoundRect(
                                            color = Color(0xFF2B4A5F),
                                            style = Stroke(
                                                width = 1.2.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                            ),
                                            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                                        )
                                    }
                                    .clickable { onAddItemAtTime(hour24) }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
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
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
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
