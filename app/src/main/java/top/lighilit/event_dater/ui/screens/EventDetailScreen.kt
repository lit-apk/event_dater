package top.lighilit.event_dater.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import top.lighilit.event_dater.R
import top.lighilit.event_dater.data.DataRepository
import top.lighilit.event_dater.data.EventDurationEntity
import top.lighilit.event_dater.data.EventEntity
import top.lighilit.event_dater.data.EventPointEntity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private enum class DetailTab(val labelRes: Int) {
    RECORD(R.string.tab_record),
    VIEW(R.string.tab_view),
    EDIT(R.string.tab_edit)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailScreen(
    eventId: Long,
    initialMode: String,
    repository: DataRepository,
    onBack: () -> Unit
) {
    var event by remember { mutableStateOf<EventEntity?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(eventId) {
        event = repository.getEventById(eventId)
    }

    val initialTab = when (initialMode) {
        "view" -> DetailTab.VIEW
        "edit" -> DetailTab.EDIT
        else -> DetailTab.RECORD
    }
    var selectedTab by remember { mutableStateOf(initialTab) }
    var showOffsetDialog by remember { mutableStateOf(false) }
    var showEditDescDialog by remember { mutableStateOf(false) }
    var showDeleteEventDialog by remember { mutableStateOf(false) }
    var durationStartTime by remember { mutableStateOf<Calendar?>(null) }

    val currentEvent = event ?: return
    val context = LocalContext.current

    DisposableEffect(currentEvent.id) {
        RecordingNotificationHolder.onStopClicked = { notificationId ->
            if (notificationId == currentEvent.id.toInt()) {
                showOffsetDialog = true
            }
        }
        onDispose {
            RecordingNotificationHolder.onStopClicked = null
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(currentEvent.name) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    }
                )
                PrimaryTabRow(selectedTabIndex = selectedTab.ordinal) {
                    DetailTab.entries.forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            text = { Text(stringResource(tab.labelRes)) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            DetailTab.RECORD -> {
                RecordTabContent(
                    currentEvent = currentEvent,
                    isRecording = durationStartTime != null,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    onRecordPoint = {
                        recordPoint(scope, repository, currentEvent.id, context)
                    },
                    onRecordDurationStart = {
                        durationStartTime = recordDurationStart()
                        toastRecordingStarted(context)
                        showRecordingNotification(context, currentEvent.name, currentEvent.id.toInt())
                    },
                    onRecordDurationStop = {
                        showOffsetDialog = true
                    }
                )
            }
            DetailTab.VIEW -> {
                ViewTabContent(
                    currentEvent = currentEvent,
                    repository = repository,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
            DetailTab.EDIT -> {
                EditTabContent(
                    currentEvent = currentEvent,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    onEditDesc = { showEditDescDialog = true },
                    onDeleteEvent = { showDeleteEventDialog = true }
                )
            }
        }
    }

    if (showOffsetDialog) {
        OffsetDialog(
            title = stringResource(R.string.offset_title),
            defaultOffset = 5,
            onDismiss = {
                showOffsetDialog = false
                durationStartTime = null
                cancelRecordingNotification(context, currentEvent.id.toInt())
            },
            onConfirm = { offset ->
                val startTime = durationStartTime ?: Calendar.getInstance()
                recordDurationStop(scope, repository, currentEvent.id, startTime, offset, context)
                showOffsetDialog = false
                durationStartTime = null
                cancelRecordingNotification(context, currentEvent.id.toInt())
            }
        )
    }

    if (showEditDescDialog) {
        EditDescDialog(
            currentDesc = currentEvent.desc,
            onDismiss = { showEditDescDialog = false },
            onConfirm = { newDesc ->
                scope.launch {
                    repository.updateEvent(currentEvent.copy(desc = newDesc))
                }
                showEditDescDialog = false
            }
        )
    }

    if (showDeleteEventDialog) {
        ConfirmDialog(
            title = stringResource(R.string.delete_event),
            message = stringResource(R.string.delete_event_confirm, currentEvent.name),
            confirmText = stringResource(R.string.delete),
            onConfirm = {
                scope.launch { repository.deleteEvent(currentEvent) }
                showDeleteEventDialog = false
                onBack()
            },
            onDismiss = { showDeleteEventDialog = false }
        )
    }
}

@Composable
fun RecordTabContent(
    currentEvent: EventEntity,
    isRecording: Boolean = false,
    modifier: Modifier = Modifier,
    onRecordPoint: () -> Unit,
    onRecordDurationStart: () -> Unit,
    onRecordDurationStop: () -> Unit
) {
    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Button(
            onClick = {
                when {
                    !currentEvent.isDur -> onRecordPoint()
                    isRecording -> onRecordDurationStop()
                    else -> onRecordDurationStart()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text(
                when {
                    !currentEvent.isDur -> stringResource(R.string.record_point)
                    isRecording -> stringResource(R.string.stop_recording)
                    else -> stringResource(R.string.start_recording)
                },
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ViewTabContent(
    currentEvent: EventEntity,
    repository: DataRepository,
    modifier: Modifier = Modifier
) {
    var showCalendar by remember { mutableStateOf(false) }
    var selectorMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<Long>() }
    val scope = rememberCoroutineScope()
    var editingPoint by remember { mutableStateOf<EventPointEntity?>(null) }
    var editingDuration by remember { mutableStateOf<EventDurationEntity?>(null) }

    Column(modifier = modifier) {
        PrimaryTabRow(selectedTabIndex = if (showCalendar) 1 else 0) {
            Tab(selected = !showCalendar, onClick = { showCalendar = false }, text = { Text(stringResource(R.string.list_view)) })
            Tab(selected = showCalendar, onClick = { showCalendar = true }, text = { Text(stringResource(R.string.calendar_view)) })
        }

        if (selectorMode && selectedIds.isNotEmpty()) {
            SelectionBar(
                count = selectedIds.size,
                onDelete = {
                    scope.launch {
                        if (currentEvent.isDur) {
                            repository.deleteDurationWithIds(selectedIds.toList())
                        } else {
                            repository.deletePointWithIds(selectedIds.toList())
                        }
                        selectedIds.clear()
                    }
                    selectorMode = false
                }
            )
        }

        val toggleSelection: (Long) -> Unit = { id ->
            selectorMode = true
            if (selectedIds.contains(id)) selectedIds.remove(id) else selectedIds.add(id)
        }

        if (currentEvent.isDur) {
            val records by repository.getDurationRecords(currentEvent.id).collectAsState(initial = emptyList())
            if (showCalendar) {
                val grouped = records.groupBy { it.date }
                CalendarGridView(
                    datesWithRecords = grouped.keys,
                    recordsForDate = { date ->
                        grouped[date]?.map { record ->
                            val (start, end) = durationSpanLabels(record)
                            "$start $end"
                        } ?: emptyList()
                    }
                )
            } else {
                DurationRecordList(
                    records = records,
                    selectorMode = selectorMode,
                    selectedIds = selectedIds,
                    onToggleSelection = toggleSelection,
                    onItemClick = { record -> editingDuration = record }
                )
            }
        } else {
            val records by repository.getPointRecords(currentEvent.id).collectAsState(initial = emptyList())
            if (showCalendar) {
                val grouped = records.groupBy { it.date }
                CalendarGridView(
                    datesWithRecords = grouped.keys,
                    recordsForDate = { date -> grouped[date]?.map { it.time } ?: emptyList() }
                )
            } else {
                GroupedList(
                    grouped = remember(records) { records.groupBy { it.date } },
                    itemIds = { records -> records.map { it.id } },
                    itemLabel = { record -> record.time },
                    selectorMode = selectorMode,
                    selectedIds = selectedIds,
                    onToggleSelection = toggleSelection,
                    onItemClick = { record -> editingPoint = record }
                )
            }
        }
    }

    editingPoint?.let { record ->
        RecordEditDialog(
            date = record.date,
            time = record.time,
            showEnd = false,
            onDismiss = { editingPoint = null },
            onConfirm = { date, time, _, _ ->
                scope.launch {
                    repository.updatePointRecord(record.copy(date = date, time = time))
                }
                editingPoint = null
            }
        )
    }

    editingDuration?.let { record ->
        RecordEditDialog(
            date = record.date,
            time = record.time,
            showEnd = true,
            endDate = record.dateEnd,
            endTime = record.timeEnd,
            onDismiss = { editingDuration = null },
            onConfirm = { date, time, endDate, endTime ->
                scope.launch {
                    repository.updateDurationRecord(
                        record.copy(date = date, time = time, dateEnd = endDate, timeEnd = endTime)
                    )
                }
                editingDuration = null
            }
        )
    }
}

@Composable
fun SelectionBar(count: Int, onDelete: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = stringResource(R.string.selected_count, count), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onDelete) { Text(stringResource(R.string.delete_selected)) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> GroupedList(
    grouped: Map<String, List<T>>,
    itemIds: (List<T>) -> List<Long>,
    itemLabel: (T) -> String,
    selectorMode: Boolean = false,
    selectedIds: List<Long> = emptyList(),
    onToggleSelection: (Long) -> Unit = {},
    onItemClick: (T) -> Unit = {}
) {
    val expandedDates = remember { mutableStateListOf<String>() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        grouped.keys.toList().sortedDescending().forEach { date ->
            val isExpanded = expandedDates.contains(date)
            val dateItems = grouped[date] ?: emptyList()

            item(key = "header_$date") {
                DateHeaderCard(
                    date = date,
                    count = dateItems.size,
                    isExpanded = isExpanded,
                    onClick = {
                        if (isExpanded) expandedDates.remove(date) else expandedDates.add(date)
                    }
                )
            }

            if (isExpanded) {
                items(dateItems, key = { "item_${itemIds(listOf(it)).first()}" }) { record ->
                    val id = itemIds(listOf(record)).first()
                    val isSelected = selectedIds.contains(id)
                    SelectableRecordCard(
                        label = itemLabel(record),
                        isSelected = isSelected,
                        selectorMode = selectorMode,
                        onClick = { if (selectorMode) onToggleSelection(id) else onItemClick(record) },
                        onLongClick = { onToggleSelection(id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DurationRecordList(
    records: List<EventDurationEntity>,
    selectorMode: Boolean = false,
    selectedIds: List<Long> = emptyList(),
    onToggleSelection: (Long) -> Unit = {},
    onItemClick: (EventDurationEntity) -> Unit = {}
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        items(records, key = { it.id }) { record ->
            val isSelected = selectedIds.contains(record.id)
            val (startLabel, endLabel) = durationSpanLabels(record)
            SelectableRecordCard(
                label = startLabel,
                sublabel = endLabel,
                isSelected = isSelected,
                selectorMode = selectorMode,
                onClick = { if (selectorMode) onToggleSelection(record.id) else onItemClick(record) },
                onLongClick = { onToggleSelection(record.id) }
            )
        }
    }
}

private fun durationSpanLabels(record: EventDurationEntity): Pair<String, String> {
    return if (record.date == record.dateEnd) {
        "${record.date} ${record.time}" to "→ ${record.timeEnd}"
    } else {
        "${record.date} ${record.time}" to "→ ${record.dateEnd} ${record.timeEnd}"
    }
}

@Composable
fun DateHeaderCard(date: String, count: Int, isExpanded: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = date, style = MaterialTheme.typography.bodyLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = if (isExpanded) stringResource(R.string.collapse) else stringResource(R.string.expand),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SelectableRecordCard(
    label: String,
    isSelected: Boolean,
    selectorMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    sublabel: String? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = if (isSelected) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        else CardDefaults.cardColors()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectorMode) {
                Checkbox(checked = isSelected, onCheckedChange = { onClick() })
                Spacer(modifier = Modifier.width(8.dp))
            }
            Column {
                Text(text = label, style = MaterialTheme.typography.bodyMedium)
                if (sublabel != null) {
                    Text(
                        text = sublabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun CalendarGridView(
    datesWithRecords: Set<String>,
    recordsForDate: (String) -> List<String>
) {
    val today = Calendar.getInstance()
    var displayYear by remember { mutableIntStateOf(today.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(today.get(Calendar.MONTH)) }
    var selectedDate by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        MonthNavigator(
            year = displayYear,
            month = displayMonth,
            onPrev = {
                if (displayMonth == 0) { displayMonth = 11; displayYear-- } else displayMonth--
            },
            onNext = {
                if (displayMonth == 11) { displayMonth = 0; displayYear++ } else displayMonth++
            }
        )

        DayOfWeekHeader()

        Spacer(modifier = Modifier.height(4.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
            CalendarGrid(
                displayYear = displayYear,
                displayMonth = displayMonth,
                today = today,
                datesWithRecords = datesWithRecords,
                onDateClick = { dateStr ->
                    selectedDate = if (selectedDate == dateStr) null else dateStr
                }
            )

            selectedDate?.let { date ->
                val items = recordsForDate(date)
                Popup(
                    offset = IntOffset(0, 200),
                    onDismissRequest = { selectedDate = null }
                ) {
                    RecordPopupCard(date = date, records = items)
                }
            }
        }
    }
}

@Composable
fun MonthNavigator(year: Int, month: Int, onPrev: () -> Unit, onNext: () -> Unit) {
    val sdf = SimpleDateFormat("yyyy-MM", Locale.getDefault())
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrev) { Text("<", style = MaterialTheme.typography.titleMedium) }
        Text(
            text = sdf.format(Calendar.getInstance().apply { set(year, month, 1) }.time),
            style = MaterialTheme.typography.titleMedium
        )
        IconButton(onClick = onNext) { Text(">", style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
fun DayOfWeekHeader() {
    val dayNames = listOf(
        stringResource(R.string.day_sun),
        stringResource(R.string.day_mon),
        stringResource(R.string.day_tue),
        stringResource(R.string.day_wed),
        stringResource(R.string.day_thu),
        stringResource(R.string.day_fri),
        stringResource(R.string.day_sat)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        dayNames.forEach { name ->
            Text(
                text = name,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun CalendarGrid(
    displayYear: Int,
    displayMonth: Int,
    today: Calendar,
    datesWithRecords: Set<String>,
    onDateClick: (String) -> Unit
) {
    val cal = Calendar.getInstance().apply { set(displayYear, displayMonth, 1); set(Calendar.DAY_OF_MONTH, 1) }
    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val rows = (firstDayOfWeek + daysInMonth + 6) / 7

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        for (row in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val dayOfMonth = row * 7 + col - firstDayOfWeek + 1
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (dayOfMonth in 1..daysInMonth) {
                            val dateStr = String.format("%04d-%02d-%02d", displayYear, displayMonth + 1, dayOfMonth)
                            CalendarDayCell(
                                dayOfMonth = dayOfMonth,
                                dateStr = dateStr,
                                hasRecord = datesWithRecords.contains(dateStr),
                                isToday = displayYear == today.get(Calendar.YEAR) &&
                                        displayMonth == today.get(Calendar.MONTH) &&
                                        dayOfMonth == today.get(Calendar.DAY_OF_MONTH),
                                onClick = { onDateClick(dateStr) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CalendarDayCell(
    dayOfMonth: Int,
    dateStr: String,
    hasRecord: Boolean,
    isToday: Boolean,
    onClick: () -> Unit
) {
    val bgColor = when {
        isToday -> MaterialTheme.colorScheme.primary
        hasRecord -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val textColor = when {
        isToday -> MaterialTheme.colorScheme.onPrimary
        hasRecord -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        color = bgColor,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = hasRecord, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = "$dayOfMonth", style = MaterialTheme.typography.bodySmall, color = textColor)
        }
    }
}

@Composable
fun RecordPopupCard(date: String, records: List<String>) {
    Card(
        modifier = Modifier.padding(horizontal = 32.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = date, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 8.dp))
            records.forEach { text ->
                Text(text = text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}

@Composable
fun EditTabContent(
    currentEvent: EventEntity,
    modifier: Modifier = Modifier,
    onEditDesc: () -> Unit,
    onDeleteEvent: () -> Unit
) {
    Column(modifier = modifier.padding(16.dp)) {
        Button(
            onClick = onEditDesc,
            modifier = Modifier.fillMaxWidth()
                .padding(vertical = 4.dp)
        ) { Text(stringResource(R.string.edit_description)) }
        Button(
            onClick = onDeleteEvent,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) { Text(stringResource(R.string.delete_event), color = MaterialTheme.colorScheme.onError) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OffsetDialog(
    title: String,
    defaultOffset: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var offsetText by remember { mutableStateOf(defaultOffset.toString()) }
    val offset = offsetText.toIntOrNull() ?: defaultOffset

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(stringResource(R.string.offset_label, offset))
                Slider(
                    value = offset.toFloat(),
                    onValueChange = { offsetText = it.toInt().toString() },
                    valueRange = 0f..300f,
                    steps = 29
                )
                OutlinedTextField(
                    value = offsetText,
                    onValueChange = { offsetText = it },
                    label = { Text(stringResource(R.string.seconds_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(offset) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
fun EditDescDialog(
    currentDesc: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var desc by remember { mutableStateOf(currentDesc) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_description)) },
        text = {
            OutlinedTextField(
                value = desc,
                onValueChange = { desc = it },
                label = { Text(stringResource(R.string.description_hint)) },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(desc) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
fun RecordEditDialog(
    date: String,
    time: String,
    showEnd: Boolean,
    endDate: String = "",
    endTime: String = "",
    onDismiss: () -> Unit,
    onConfirm: (date: String, time: String, endDate: String, endTime: String) -> Unit
) {
    var dateText by remember { mutableStateOf(date) }
    var timeText by remember { mutableStateOf(time) }
    var endDateText by remember { mutableStateOf(endDate) }
    var endTimeText by remember { mutableStateOf(endTime) }

    Dialog(onDismissRequest = onDismiss) {
        Card(elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.edit_record),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text(stringResource(R.string.date_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = timeText,
                    onValueChange = { timeText = it },
                    label = { Text(stringResource(R.string.time_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (showEnd) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = endDateText,
                        onValueChange = { endDateText = it },
                        label = { Text(stringResource(R.string.end_date_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = endTimeText,
                        onValueChange = { endTimeText = it },
                        label = { Text(stringResource(R.string.end_time_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    TextButton(
                        onClick = { onConfirm(dateText, timeText, endDateText, endTimeText) }
                    ) { Text(stringResource(R.string.save)) }
                }
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "OK",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmText, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}