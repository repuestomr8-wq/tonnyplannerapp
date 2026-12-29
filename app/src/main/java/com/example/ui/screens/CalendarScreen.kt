package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.repository.CalendarContentState
import com.example.data.repository.CalendarSyncConnectionState
import com.example.data.repository.CalendarSyncUiState
import com.example.model.ItemType
import com.example.model.TaskOrHabit
import com.example.ui.components.ColorfulCalendarIcon
import com.example.ui.components.PlannerItemIcons
import com.example.ui.theme.TonnyPlannerTheme
import com.example.ui.theme.TonnyAmber
import com.example.ui.theme.TonnyAmberBright
import com.example.ui.theme.TonnyAmberSoft
import com.example.ui.theme.TonnyBg
import com.example.ui.theme.TonnyBgGradientTop
import com.example.ui.theme.TonnyBorder
import com.example.ui.theme.TonnyCoral
import com.example.ui.theme.TonnyCoralSoft
import com.example.ui.theme.TonnyCyan
import com.example.ui.theme.TonnyCyanBright
import com.example.ui.theme.TonnyCyanSoft
import com.example.ui.theme.TonnyEmerald
import com.example.ui.theme.TonnyEmeraldBright
import com.example.ui.theme.TonnyEmeraldSoft
import com.example.ui.theme.TonnySurface
import com.example.ui.theme.TonnySurfaceElevated
import com.example.ui.theme.TonnySurfaceHighlight
import com.example.ui.theme.TonnyTextMuted
import com.example.ui.theme.TonnyTextPrimary
import com.example.ui.theme.TonnyTextSecondary
import com.example.ui.viewmodel.TonnyPlannerUiState
import com.example.utils.DateTimeUtils
import kotlinx.coroutines.launch

private sealed interface CalendarTimelineEntry {
    val key: String

    data class ItemEntry(
        val item: TaskOrHabit,
        val isAllDay: Boolean
    ) : CalendarTimelineEntry {
        override val key: String = "item-${item.id}"
    }

    data class NextTaskNotice(
        val deltaMinutes: Int,
        val targetStartTime: String
    ) : CalendarTimelineEntry {
        override val key: String = "next-task-notice"
    }
}

private fun buildTimelineEntries(
    dayItems: List<TaskOrHabit>,
    selectedDate: String,
    todayIso: String,
    nowMinutes: Int
): List<CalendarTimelineEntry> {
    val allDayItems = dayItems
        .filter { DateTimeUtils.parseMinutesOfDay(it.startTime) == null }
        .sortedBy { it.title.lowercase() }

    val timedItems = dayItems
        .filter { DateTimeUtils.parseMinutesOfDay(it.startTime) != null }
        .sortedWith(
            compareBy<TaskOrHabit>(
                { DateTimeUtils.parseMinutesOfDay(it.startTime) ?: Int.MAX_VALUE },
                { DateTimeUtils.parseMinutesOfDay(it.endTime) ?: Int.MAX_VALUE },
                { it.title.lowercase() }
            )
        )

    val entries = mutableListOf<CalendarTimelineEntry>()
    allDayItems.forEach { entries.add(CalendarTimelineEntry.ItemEntry(it, isAllDay = true)) }

    val nextPendingTimed = if (selectedDate == todayIso) {
        timedItems.firstOrNull { item ->
            val minutes = DateTimeUtils.parseMinutesOfDay(item.startTime)
            !item.completed && minutes != null && minutes > nowMinutes
        }
    } else {
        null
    }

    var noticeInserted = false
    timedItems.forEach { item ->
        if (!noticeInserted && nextPendingTimed != null && item.id == nextPendingTimed.id) {
            val targetMinutes = DateTimeUtils.parseMinutesOfDay(item.startTime) ?: nowMinutes
            val delta = (targetMinutes - nowMinutes).coerceAtLeast(1)
            entries.add(
                CalendarTimelineEntry.NextTaskNotice(
                    deltaMinutes = delta,
                    targetStartTime = item.startTime.orEmpty()
                )
            )
            noticeInserted = true
        }
        entries.add(CalendarTimelineEntry.ItemEntry(item, isAllDay = false))
    }

    return entries
}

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
    onDuplicateItem: (TaskOrHabit) -> Unit = {},
    onAddItemAtTime: (String?) -> Unit,
    onToggleGoogleSync: (Boolean) -> Unit = {},
    onConfirmGoogleAuth: () -> Unit = {},
    onCancelGoogleAuth: () -> Unit = {},
    onManualSync: () -> Unit = {},
    onToggleCalendarNotifications: (Boolean) -> Unit = {},
    onRetryLoad: () -> Unit = {},
    onDismissFeedback: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val todayIso = remember { DateTimeUtils.todayIso() }
    val nowMinutes = remember(uiState.selectedDate, uiState.allItems) {
        DateTimeUtils.nowMinutesOfDay()
    }
    val weekDays = remember(uiState.calendarWeekAnchor, todayIso) {
        DateTimeUtils.getWeekDays(uiState.calendarWeekAnchor, todayIso)
    }
    val use24h = uiState.userProfile.preferences.use24HourFormat
    val dayItems = uiState.selectedDateItems
    val timelineEntries = remember(dayItems, uiState.selectedDate, todayIso, nowMinutes) {
        buildTimelineEntries(
            dayItems = dayItems,
            selectedDate = uiState.selectedDate,
            todayIso = todayIso,
            nowMinutes = nowMinutes
        )
    }

    val effectiveState = when {
        uiState.calendarContentState == CalendarContentState.CONTENT && dayItems.isEmpty() ->
            CalendarContentState.EMPTY
        else -> uiState.calendarContentState
    }

    var actionTask by remember { mutableStateOf<TaskOrHabit?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleCalendarNotifications(granted)
    }

    val handleNotificationsToggle: (Boolean) -> Unit = { desired ->
        if (!desired) {
            onToggleCalendarNotifications(false)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = Manifest.permission.POST_NOTIFICATIONS
            val alreadyGranted = ContextCompat.checkSelfPermission(
                context,
                permission
            ) == PackageManager.PERMISSION_GRANTED
            if (alreadyGranted) {
                onToggleCalendarNotifications(true)
            } else {
                notificationPermissionLauncher.launch(permission)
            }
        } else {
            onToggleCalendarNotifications(true)
        }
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
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("calendar_screen"),
            containerColor = Color.Transparent,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { onAddItemAtTime(null) },
                    modifier = Modifier
                        .size(58.dp)
                        .testTag("calendar_add_button"),
                    shape = CircleShape,
                    containerColor = TonnyCyan,
                    contentColor = Color.White,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Agregar elemento al calendario",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        ) { scaffoldPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(scaffoldPadding)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(4.dp))

                // Fixed Header: Calendario + mes/año + engranaje
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onJumpToToday),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ColorfulCalendarIcon(size = 36.dp)
                        Column {
                            Text(
                                text = "Calendario",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TonnyTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = DateTimeUtils.formatMonthYear(uiState.calendarWeekAnchor),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TonnyTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("calendar_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Ajustes del calendario",
                            tint = TonnyTextSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Weekly Strip (lun–dom) with horizontal swipe (HorizontalPager), day circles, and amber dots
                val basePagerIndex = 500
                val currentWeekOffset = remember(uiState.calendarWeekAnchor, todayIso) {
                    DateTimeUtils.weeksBetween(todayIso, uiState.calendarWeekAnchor)
                }
                val targetPage = (basePagerIndex + currentWeekOffset).coerceIn(0, 1000)
                val pagerState = rememberPagerState(
                    initialPage = targetPage,
                    pageCount = { 1001 }
                )

                LaunchedEffect(targetPage) {
                    if (pagerState.currentPage != targetPage) {
                        pagerState.animateScrollToPage(targetPage)
                    }
                }

                LaunchedEffect(pagerState) {
                    snapshotFlow { pagerState.settledPage }.collect { settled ->
                        val deltaWeeks = settled - targetPage
                        if (deltaWeeks != 0) {
                            onShiftWeek(deltaWeeks)
                        }
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calendar_week_pager")
                ) { page ->
                    val pageAnchor = remember(page, todayIso) {
                        DateTimeUtils.addDays(todayIso, (page - basePagerIndex) * 7)
                    }
                    val pageWeekDays = remember(pageAnchor, todayIso) {
                        DateTimeUtils.getWeekDays(pageAnchor, todayIso)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        pageWeekDays.forEach { day ->
                            val isSelected = day.isoDate == uiState.selectedDate
                            val hasItems = uiState.allItems.any { it.scheduledDate == day.isoDate }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("calendar_day_${day.isoDate}")
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectDate(day.isoDate) }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = day.dayShort.lowercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) TonnyTextPrimary else TonnyTextSecondary,
                                    maxLines = 1
                                )
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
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

                // Inline feedbackBanner (shown only when there is a message)
                val bannerText = uiState.feedbackBanner
                if (!bannerText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    CalendarFeedbackBanner(
                        message = bannerText,
                        isError = effectiveState == CalendarContentState.ERROR_WITH_CACHE,
                        onDismiss = onDismissFeedback
                    )
                }

                // Offline indicator bar (preserving local cache)
                if (effectiveState == CalendarContentState.OFFLINE) {
                    Spacer(modifier = Modifier.height(8.dp))
                    CalendarOfflineBanner()
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Fixed Timeline Header with accurate count (excluding next-task notice)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LÍNEA DE TIEMPO",
                        style = MaterialTheme.typography.labelMedium,
                        color = TonnyTextSecondary
                    )
                    val countLabel = if (dayItems.size == 1) {
                        "1 elemento en el día"
                    } else {
                        "${dayItems.size} elementos en el día"
                    }
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = TonnyTextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Main content area: LazyColumn(weight(1f)) with no nested scroll
                when (effectiveState) {
                    CalendarContentState.LOADING -> {
                        CalendarLoadingSkeleton(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }

                    CalendarContentState.ERROR_NO_CACHE -> {
                        CalendarErrorNoCacheState(
                            onRetry = onRetryLoad,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }

                    CalendarContentState.EMPTY -> {
                        CalendarEmptyState(
                            selectedDateLabel = DateTimeUtils.formatReadableDate(uiState.selectedDate),
                            onAddItem = { onAddItemAtTime(null) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }

                    CalendarContentState.CONTENT,
                    CalendarContentState.ERROR_WITH_CACHE,
                    CalendarContentState.OFFLINE -> {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            shape = RoundedCornerShape(24.dp),
                            color = TonnySurface.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, TonnyBorder.copy(alpha = 0.5f))
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("calendar_timeline_list"),
                                contentPadding = PaddingValues(
                                    start = 10.dp,
                                    end = 4.dp,
                                    top = 8.dp,
                                    bottom = 96.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                item(key = "timeline-top-cap") {
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                                itemsIndexed(
                                    items = timelineEntries,
                                    key = { _, entry -> entry.key }
                                ) { index, entry ->
                                    val showTopLine = index > 0
                                    val showBottomLine = index < timelineEntries.lastIndex
                                    when (entry) {
                                        is CalendarTimelineEntry.ItemEntry -> {
                                            CalendarTimelineItemRow(
                                                item = entry.item,
                                                isAllDay = entry.isAllDay,
                                                use24HourFormat = use24h,
                                                showTopLine = showTopLine,
                                                showBottomLine = showBottomLine,
                                                onCardClick = { actionTask = entry.item },
                                                onToggle = { onToggleItem(entry.item) }
                                            )
                                        }

                                        is CalendarTimelineEntry.NextTaskNotice -> {
                                            CalendarNextTaskNoticeRow(
                                                notice = entry,
                                                use24HourFormat = use24h,
                                                showTopLine = showTopLine,
                                                showBottomLine = showBottomLine
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        CalendarSettingsBottomSheet(
            syncState = uiState.calendarSync,
            notificationsEnabled = uiState.userProfile.preferences.calendarNotificationsEnabled,
            onToggleGoogleSync = onToggleGoogleSync,
            onManualSync = onManualSync,
            onToggleNotifications = handleNotificationsToggle,
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (uiState.calendarSync.pendingAuthConfirmation) {
        AlertDialog(
            onDismissRequest = onCancelGoogleAuth,
            containerColor = TonnySurfaceElevated,
            titleContentColor = TonnyTextPrimary,
            textContentColor = TonnyTextSecondary,
            title = { Text("Conectar Google Calendar") },
            text = {
                Text(
                    "Esta fase usa una simulación local sin OAuth real. ¿Confirmar autorización simulada para probar los estados de sincronización?"
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmGoogleAuth,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TonnyCyan,
                        contentColor = Color.White
                    )
                ) {
                    Text("Autorizar")
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelGoogleAuth) {
                    Text("Cancelar", color = TonnyTextSecondary)
                }
            }
        )
    }

    actionTask?.let { task ->
        TaskActionsBottomSheet(
            task = task,
            onDelete = {
                onDeleteItem(task)
                actionTask = null
            },
            onDuplicate = {
                onDuplicateItem(task)
                actionTask = null
            },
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

/**
 * Exact column geometry:
 * [hora 44][8][nodo 56][12][contenido weight(1f)][8][check 48]
 */
@Composable
private fun CalendarTimelineItemRow(
    item: TaskOrHabit,
    isAllDay: Boolean,
    use24HourFormat: Boolean,
    showTopLine: Boolean,
    showBottomLine: Boolean,
    onCardClick: () -> Unit,
    onToggle: () -> Unit
) {
    val timeColumnText = if (isAllDay) {
        "Todo\nel día"
    } else {
        DateTimeUtils.formatDisplayTime(item.startTime, use24HourFormat)
            .substringBefore(" ")
    }
    val detailTimeText = if (isAllDay) {
        "Todo el día"
    } else {
        DateTimeUtils.formatTimeRange(item.startTime, item.endTime, use24HourFormat)
            ?: DateTimeUtils.formatDisplayTime(item.startTime, use24HourFormat)
    }
    val nodeVisual = resolveTimelineNodeVisual(item, isAllDay)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // [hora 44]
        Text(
            text = timeColumnText,
            modifier = Modifier.width(44.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (item.completed) TonnyTextMuted else TonnyTextSecondary,
            maxLines = 2
        )

        // [8]
        Spacer(modifier = Modifier.width(8.dp))

        // [nodo 56] with dashed vertical connector line
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(64.dp),
            contentAlignment = Alignment.Center
        ) {
            DashedVerticalConnector(
                showTop = showTopLine,
                showBottom = showBottomLine,
                centerClearanceDp = 24.dp,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(nodeVisual.background)
                    .border(
                        width = 1.dp,
                        color = nodeVisual.border,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = nodeVisual.icon,
                    contentDescription = null,
                    tint = nodeVisual.tint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // [12]
        Spacer(modifier = Modifier.width(12.dp))

        // [contenido weight(1f)]
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onCardClick)
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = detailTimeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isAllDay) TonnyCyanBright else TonnyTextSecondary
                )
                if (item.type == ItemType.HABIT) {
                    Icon(
                        imageVector = Icons.Rounded.Repeat,
                        contentDescription = "Hábito recurrente",
                        tint = TonnyEmeraldBright,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (item.completed) TonnyTextSecondary else TonnyTextPrimary
            )
        }

        // [8]
        Spacer(modifier = Modifier.width(8.dp))

        // [check 48] -> 48 dp touch target with centered 24 dp visual circle
        Box(
            modifier = Modifier
                .size(48.dp)
                .testTag("calendar_check_${item.id}")
                .clip(CircleShape)
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (item.completed) TonnyEmerald else Color.Transparent)
                    .border(
                        width = 2.dp,
                        color = if (item.completed) TonnyEmerald else TonnyBorderStrong(item),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (item.completed) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Marcar ${item.title} como pendiente",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Marcar ${item.title} como completada",
                        tint = Color.Transparent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

private fun TonnyBorderStrong(item: TaskOrHabit): Color =
    if (item.type == ItemType.HABIT) TonnyEmerald.copy(alpha = 0.65f) else Color(0xFF476477)

@Composable
private fun CalendarNextTaskNoticeRow(
    notice: CalendarTimelineEntry.NextTaskNotice,
    use24HourFormat: Boolean,
    showTopLine: Boolean,
    showBottomLine: Boolean
) {
    val countdown = DateTimeUtils.formatCountdownMinutes(notice.deltaMinutes)
    val timeText = DateTimeUtils.formatDisplayTime(notice.targetStartTime, use24HourFormat)
        .substringBefore(" ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // [hora 44]
        Text(
            text = timeText,
            modifier = Modifier.width(44.dp),
            style = MaterialTheme.typography.labelSmall,
            color = TonnyTextMuted,
            maxLines = 1
        )

        // [8]
        Spacer(modifier = Modifier.width(8.dp))

        // [nodo 56] small dot on dashed line
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(48.dp),
            contentAlignment = Alignment.Center
        ) {
            DashedVerticalConnector(
                showTop = showTopLine,
                showBottom = showBottomLine,
                centerClearanceDp = 5.dp,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(TonnyAmberBright)
            )
        }

        // [12]
        Spacer(modifier = Modifier.width(12.dp))

        // [contenido weight(1f)] subtle notice box
        Surface(
            modifier = Modifier
                .weight(1f)
                .testTag("calendar_next_task_notice"),
            shape = RoundedCornerShape(12.dp),
            color = TonnyAmberSoft,
            border = BorderStroke(1.dp, TonnyAmber.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = TonnyAmberBright,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Prepárate, faltan $countdown para la próxima tarea.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TonnyTextPrimary
                )
            }
        }

        // [8] + [48] empty spacer to align strictly with item rows
        Spacer(modifier = Modifier.width(56.dp))
    }
}

@Composable
private fun DashedVerticalConnector(
    showTop: Boolean,
    showBottom: Boolean,
    centerClearanceDp: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val x = size.width / 2f
        val centerY = size.height / 2f
        val clearancePx = centerClearanceDp.toPx()
        val pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        val lineColor = Color(0xFF2B4A5F)
        val topEnd = (centerY - clearancePx).coerceAtLeast(0f)
        val bottomStart = (centerY + clearancePx).coerceAtMost(size.height)
        if (showTop && topEnd > 0f) {
            drawLine(
                color = lineColor,
                start = Offset(x, 0f),
                end = Offset(x, topEnd),
                strokeWidth = 3f,
                pathEffect = pathEffect
            )
        }
        if (showBottom && bottomStart < size.height) {
            drawLine(
                color = lineColor,
                start = Offset(x, bottomStart),
                end = Offset(x, size.height),
                strokeWidth = 3f,
                pathEffect = pathEffect
            )
        }
    }
}

private data class TimelineNodeVisual(
    val icon: ImageVector,
    val background: Color,
    val border: Color,
    val tint: Color
)

private fun resolveTimelineNodeVisual(item: TaskOrHabit, isAllDay: Boolean): TimelineNodeVisual {
    val customIcon = PlannerItemIcons.resolve(item.iconKey)
    val lowerTitle = item.title.lowercase()
    return when {
        item.completed -> TimelineNodeVisual(
            icon = customIcon ?: Icons.Rounded.Check,
            background = TonnyEmeraldSoft,
            border = TonnyEmerald.copy(alpha = 0.6f),
            tint = TonnyEmeraldBright
        )
        customIcon != null -> TimelineNodeVisual(
            icon = customIcon,
            background = if (item.type == ItemType.HABIT) TonnyEmeraldSoft else TonnyCyanSoft,
            border = if (item.type == ItemType.HABIT) TonnyEmerald.copy(alpha = 0.5f) else TonnyCyan.copy(alpha = 0.5f),
            tint = if (item.type == ItemType.HABIT) TonnyEmeraldBright else TonnyCyanBright
        )
        lowerTitle.contains("desconexión") || lowerTitle.contains("dormir") || lowerTitle.contains("noche") ->
            TimelineNodeVisual(
                icon = Icons.Rounded.Bedtime,
                background = Color(0xFF1F2B3E),
                border = Color(0xFF3E526F),
                tint = Color(0xFF9AC5F4)
            )
        lowerTitle.contains("levantar") || lowerTitle.contains("alarma") || lowerTitle.contains("despertar") ->
            TimelineNodeVisual(
                icon = Icons.Outlined.Alarm,
                background = TonnyCyanSoft,
                border = TonnyCyan.copy(alpha = 0.55f),
                tint = TonnyCyanBright
            )
        isAllDay -> TimelineNodeVisual(
            icon = Icons.Rounded.Event,
            background = TonnyAmberSoft,
            border = TonnyAmber.copy(alpha = 0.5f),
            tint = TonnyAmberBright
        )
        item.type == ItemType.HABIT -> TimelineNodeVisual(
            icon = Icons.Rounded.Repeat,
            background = TonnyEmeraldSoft,
            border = TonnyEmerald.copy(alpha = 0.5f),
            tint = TonnyEmeraldBright
        )
        else -> TimelineNodeVisual(
            icon = Icons.Rounded.TaskAlt,
            background = TonnySurfaceHighlight,
            border = TonnyBorder,
            tint = TonnyTextPrimary
        )
    }
}

@Composable
private fun CalendarFeedbackBanner(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_feedback_banner"),
        shape = RoundedCornerShape(14.dp),
        color = if (isError) TonnyCoralSoft else TonnySurfaceElevated,
        border = BorderStroke(1.dp, if (isError) TonnyCoral.copy(alpha = 0.5f) else TonnyBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isError) Icons.Outlined.ErrorOutline else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (isError) TonnyCoral else TonnyCyanBright,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = TonnyTextPrimary
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cerrar aviso",
                    tint = TonnyTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CalendarOfflineBanner() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_offline_banner"),
        shape = RoundedCornerShape(12.dp),
        color = TonnyAmberSoft,
        border = BorderStroke(1.dp, TonnyAmber.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = TonnyAmberBright,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Sin conexión. Mostrando datos locales guardados.",
                style = MaterialTheme.typography.bodySmall,
                color = TonnyTextPrimary
            )
        }
    }
}

@Composable
private fun CalendarLoadingSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.testTag("calendar_loading_skeleton"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(4) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(TonnySurface)
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(TonnySurfaceHighlight)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(TonnySurfaceHighlight)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.4f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(TonnySurfaceHighlight)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(TonnySurfaceHighlight)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(TonnySurfaceHighlight)
                )
            }
        }
    }
}

@Composable
private fun CalendarEmptyState(
    selectedDateLabel: String,
    onAddItem: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.testTag("calendar_empty_state"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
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
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(TonnyCyanSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Event,
                        contentDescription = null,
                        tint = TonnyCyanBright,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = "Sin eventos para $selectedDateLabel",
                    style = MaterialTheme.typography.titleMedium,
                    color = TonnyTextPrimary
                )
                Text(
                    text = "Agrega una tarea o hábito para armar tu línea de tiempo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TonnyTextSecondary
                )
                Button(
                    onClick = onAddItem,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TonnyCyan,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Agregar elemento")
                }
            }
        }
    }
}

@Composable
private fun CalendarErrorNoCacheState(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.testTag("calendar_error_no_cache"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = TonnySurface,
            border = BorderStroke(1.dp, TonnyCoral.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = TonnyCoral,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = "No se pudo cargar el calendario",
                    style = MaterialTheme.typography.titleMedium,
                    color = TonnyTextPrimary
                )
                Text(
                    text = "No hay datos guardados para mostrar en este momento.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TonnyTextSecondary
                )
                Button(
                    onClick = onRetry,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TonnyCyan,
                        contentColor = Color.White
                    )
                ) {
                    Text("Reintentar")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarSettingsBottomSheet(
    syncState: CalendarSyncUiState,
    notificationsEnabled: Boolean,
    onToggleGoogleSync: (Boolean) -> Unit,
    onManualSync: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TonnySurface,
        contentColor = TonnyTextPrimary
    ) {
        CalendarSettingsContent(
            syncState = syncState,
            notificationsEnabled = notificationsEnabled,
            onToggleGoogleSync = onToggleGoogleSync,
            onManualSync = onManualSync,
            onToggleNotifications = onToggleNotifications
        )
    }
}

@Composable
private fun CalendarSettingsContent(
    syncState: CalendarSyncUiState,
    notificationsEnabled: Boolean,
    onToggleGoogleSync: (Boolean) -> Unit,
    onManualSync: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Ajustes del calendario",
            style = MaterialTheme.typography.titleLarge,
            color = TonnyTextPrimary
        )

        // Google Calendar Sync card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = TonnySurfaceElevated,
            border = BorderStroke(1.dp, TonnyBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Conectar Google Calendar",
                            style = MaterialTheme.typography.titleSmall,
                            color = TonnyTextPrimary
                        )
                        Text(
                            text = "Solo local por ahora. Desactivar conserva tus datos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TonnyTextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = syncState.isEnabled,
                        onCheckedChange = onToggleGoogleSync,
                        modifier = Modifier.testTag("switch_google_calendar_sync"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = TonnyCyan
                        )
                    )
                }

                HorizontalDivider(color = TonnyBorder)

                // Explicit connection state display
                when (syncState.connectionState) {
                    CalendarSyncConnectionState.DISCONNECTED -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudOff,
                                    contentDescription = null,
                                    tint = TonnyTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Solo local",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TonnyTextSecondary
                                )
                            }
                            Text(
                                text = "Pendiente: OAuth 2.0 (scope calendar.events), token/refresh en servidor y pull/push bidireccional.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TonnyTextMuted
                            )
                        }
                    }

                    CalendarSyncConnectionState.SYNCING -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = TonnyCyanBright,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Comprobando estado local...",
                                style = MaterialTheme.typography.bodySmall,
                                color = TonnyCyanBright
                            )
                        }
                    }

                    CalendarSyncConnectionState.CONNECTED -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CloudOff,
                                            contentDescription = null,
                                            tint = TonnyAmberBright,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Solo local (sin OAuth real)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TonnyAmberBright
                                        )
                                    }
                                    Text(
                                        text = "Última prueba local: ${syncState.lastSyncedAtLabel ?: "Reciente"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TonnyTextSecondary
                                    )
                                }
                                OutlinedButton(
                                    onClick = onManualSync,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, TonnyCyan.copy(alpha = 0.55f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Sync,
                                        contentDescription = "Probar estado",
                                        tint = TonnyCyanBright,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Probar", color = TonnyCyanBright)
                                }
                            }
                            Text(
                                text = "Falta OAuth con scope calendar.events, token/refresh y pull/push con Google Calendar API.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TonnyTextMuted
                            )
                        }
                    }

                    CalendarSyncConnectionState.ERROR -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = TonnyCoral,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = syncState.errorMessage ?: "Error al sincronizar",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TonnyCoral
                                )
                            }
                            if (!syncState.lastSyncedAtLabel.isNullOrBlank()) {
                                Text(
                                    text = "Última sync conservada: ${syncState.lastSyncedAtLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TonnyTextSecondary
                                )
                            }
                            OutlinedButton(
                                onClick = onManualSync,
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, TonnyCoral.copy(alpha = 0.55f))
                            ) {
                                Text("Reintentar / Reconectar", color = TonnyCoral)
                            }
                        }
                    }
                }
            }
        }

        // Independent Tonny Calendar Notifications Switch
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = TonnySurfaceElevated,
            border = BorderStroke(1.dp, TonnyBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = TonnyAmberBright,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Notificaciones del calendario",
                            style = MaterialTheme.typography.titleSmall,
                            color = TonnyTextPrimary
                        )
                        Text(
                            text = "Recordatorios de Tonny. No apaga tus alarmas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TonnyTextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = notificationsEnabled,
                    onCheckedChange = onToggleNotifications,
                    modifier = Modifier.testTag("switch_calendar_notifications"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = TonnyEmerald
                    )
                )
            }
        }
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
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = TonnySurfaceElevated
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(TonnyCyan),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (task.type == ItemType.HABIT) Icons.Rounded.Repeat else Icons.Rounded.TaskAlt,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = task.startTime ?: "Todo el día",
                            style = MaterialTheme.typography.bodySmall,
                            color = TonnyTextSecondary
                        )
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TonnyTextPrimary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDelete()
                        scope.launch {
                            sheetState.hide()
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, TonnyCoral),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Eliminar tarea",
                        tint = TonnyCoral,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Eliminar", style = MaterialTheme.typography.labelSmall, color = TonnyCoral)
                }

                OutlinedButton(
                    onClick = {
                        onDuplicate()
                        scope.launch {
                            sheetState.hide()
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, TonnyCyan),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Duplicar tarea",
                        tint = TonnyCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Duplicar", style = MaterialTheme.typography.labelSmall, color = TonnyCyan)
                }

                OutlinedButton(
                    onClick = {
                        onFinish()
                        scope.launch {
                            sheetState.hide()
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, TonnyEmeraldBright),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Finalizar tarea",
                        tint = TonnyEmeraldBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        if (task.completed) "Reabrir" else "Listo",
                        style = MaterialTheme.typography.labelSmall,
                        color = TonnyEmeraldBright
                    )
                }
            }

            Button(
                onClick = {
                    onEdit(task)
                    scope.launch {
                        sheetState.hide()
                        onDismiss()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TonnyCyan,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Create,
                    contentDescription = "Editar tarea",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Editar tarea", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// --- Previews for key states ---

private fun previewSampleItems(dateIso: String): List<TaskOrHabit> = listOf(
    TaskOrHabit(
        id = "p-all-day",
        title = "Entrega sprint Q4",
        type = ItemType.TASK,
        scheduledDate = dateIso,
        startTime = null,
        endTime = null,
        completed = false,
        completedAt = null,
        xpAwarded = 0
    ),
    TaskOrHabit(
        id = "p-1",
        title = "¡Hora de levantarse!",
        type = ItemType.HABIT,
        scheduledDate = dateIso,
        startTime = "06:50",
        endTime = "07:05",
        completed = true,
        completedAt = "${dateIso}T06:55:00",
        xpAwarded = 15
    ),
    TaskOrHabit(
        id = "p-2",
        title = "Revisar mi prioridad principal de hoy",
        type = ItemType.HABIT,
        scheduledDate = dateIso,
        startTime = "09:00",
        endTime = "09:30",
        completed = false,
        completedAt = null,
        xpAwarded = 0
    ),
    TaskOrHabit(
        id = "p-3",
        title = "Lectura técnica (15 págs)",
        type = ItemType.TASK,
        scheduledDate = dateIso,
        startTime = "10:00",
        endTime = "10:45",
        completed = false,
        completedAt = null,
        xpAwarded = 0
    ),
    TaskOrHabit(
        id = "p-4",
        title = "Desconexión",
        type = ItemType.HABIT,
        scheduledDate = dateIso,
        startTime = "21:35",
        endTime = "22:00",
        completed = false,
        completedAt = null,
        xpAwarded = 0
    )
)

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun CalendarScreenContentPreview() {
    val today = "2026-12-22"
    TonnyPlannerTheme {
        CalendarScreen(
            uiState = TonnyPlannerUiState(
                selectedDate = today,
                calendarWeekAnchor = today,
                allItems = previewSampleItems(today),
                calendarContentState = CalendarContentState.CONTENT
            ),
            onSelectDate = {},
            onShiftWeek = {},
            onJumpToToday = {},
            onToggleItem = {},
            onEditItem = {},
            onFocusItem = {},
            onDeleteItem = {},
            onAddItemAtTime = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 760)
@Composable
private fun CalendarScreenLoadingPreview() {
    val today = "2026-12-22"
    TonnyPlannerTheme {
        CalendarScreen(
            uiState = TonnyPlannerUiState(
                selectedDate = today,
                calendarWeekAnchor = today,
                allItems = emptyList(),
                calendarContentState = CalendarContentState.LOADING
            ),
            onSelectDate = {},
            onShiftWeek = {},
            onJumpToToday = {},
            onToggleItem = {},
            onEditItem = {},
            onFocusItem = {},
            onDeleteItem = {},
            onAddItemAtTime = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun CalendarScreenEmptyPreview() {
    val today = "2026-12-22"
    TonnyPlannerTheme {
        CalendarScreen(
            uiState = TonnyPlannerUiState(
                selectedDate = today,
                calendarWeekAnchor = today,
                allItems = emptyList(),
                calendarContentState = CalendarContentState.EMPTY
            ),
            onSelectDate = {},
            onShiftWeek = {},
            onJumpToToday = {},
            onToggleItem = {},
            onEditItem = {},
            onFocusItem = {},
            onDeleteItem = {},
            onAddItemAtTime = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun CalendarScreenErrorNoCachePreview() {
    val today = "2026-12-22"
    TonnyPlannerTheme {
        CalendarScreen(
            uiState = TonnyPlannerUiState(
                selectedDate = today,
                calendarWeekAnchor = today,
                allItems = emptyList(),
                calendarContentState = CalendarContentState.ERROR_NO_CACHE
            ),
            onSelectDate = {},
            onShiftWeek = {},
            onJumpToToday = {},
            onToggleItem = {},
            onEditItem = {},
            onFocusItem = {},
            onDeleteItem = {},
            onAddItemAtTime = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun CalendarScreenErrorWithCachePreview() {
    val today = "2026-12-22"
    TonnyPlannerTheme {
        CalendarScreen(
            uiState = TonnyPlannerUiState(
                selectedDate = today,
                calendarWeekAnchor = today,
                allItems = previewSampleItems(today),
                calendarContentState = CalendarContentState.ERROR_WITH_CACHE,
                feedbackBanner = "No se pudo actualizar. Mostrando tu caché local."
            ),
            onSelectDate = {},
            onShiftWeek = {},
            onJumpToToday = {},
            onToggleItem = {},
            onEditItem = {},
            onFocusItem = {},
            onDeleteItem = {},
            onAddItemAtTime = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun CalendarScreenOfflinePreview() {
    val today = "2026-12-22"
    TonnyPlannerTheme {
        CalendarScreen(
            uiState = TonnyPlannerUiState(
                selectedDate = today,
                calendarWeekAnchor = today,
                allItems = previewSampleItems(today),
                calendarContentState = CalendarContentState.OFFLINE
            ),
            onSelectDate = {},
            onShiftWeek = {},
            onJumpToToday = {},
            onToggleItem = {},
            onEditItem = {},
            onFocusItem = {},
            onDeleteItem = {},
            onAddItemAtTime = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, backgroundColor = 0xFF11222E)
@Composable
private fun CalendarSettingsContentPreview() {
    TonnyPlannerTheme {
        CalendarSettingsContent(
            syncState = CalendarSyncUiState(
                isEnabled = true,
                connectionState = CalendarSyncConnectionState.CONNECTED,
                lastSyncedAtLabel = "Hoy, 10:15"
            ),
            notificationsEnabled = true,
            onToggleGoogleSync = {},
            onManualSync = {},
            onToggleNotifications = {}
        )
    }
}
