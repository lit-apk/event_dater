package top.lighilit.event_dater.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import top.lighilit.event_dater.R
import top.lighilit.event_dater.data.DataRepository
import top.lighilit.event_dater.data.EventEntity
import kotlinx.coroutines.launch
import java.util.Calendar

private enum class EventListTab(val labelRes: Int, val mode: String) {
    RECORD(R.string.tab_record, "record"),
    VIEW(R.string.tab_view, "view"),
    EDIT(R.string.tab_edit, "edit")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventListScreen(
    repository: DataRepository,
    onEventClick: (Long, String) -> Unit,
    onSettingsClick: () -> Unit
) {
    val allEvents by repository.getAllEvents().collectAsState(initial = emptyList())
    var selectedTab by remember { mutableStateOf(EventListTab.RECORD) }
    var showCreateDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var durationStartTimes by remember { mutableStateOf(mapOf<Long, Calendar>()) }

    DisposableEffect(Unit) {
        RecordingNotificationHolder.onStopClicked = { notificationId ->
            val eventId = notificationId.toLong()
            val existingStart = durationStartTimes[eventId]
            if (existingStart != null) {
                recordDurationStop(scope, repository, eventId, existingStart, 5, context)
                durationStartTimes = durationStartTimes - eventId
                cancelRecordingNotification(context, notificationId)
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
                    title = { Text(stringResource(R.string.app_name)) },
                    actions = {
                        IconButton(onClick = onSettingsClick) {
                            Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings))
                        }
                    }
                )
                PrimaryTabRow(selectedTabIndex = selectedTab.ordinal) {
                    EventListTab.entries.forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            text = { Text(stringResource(tab.labelRes)) }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_event))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(allEvents) { event ->
                EventCard(
                    event = event,
                    isRecording = durationStartTimes.containsKey(event.id),
                    onClick = {
                        if (selectedTab == EventListTab.RECORD) {
                            if (event.isDur) {
                                val existingStart = durationStartTimes[event.id]
                                if (existingStart != null) {
                                    recordDurationStop(scope, repository, event.id, existingStart, 5, context)
                                    durationStartTimes = durationStartTimes - event.id
                                    cancelRecordingNotification(context, event.id.toInt())
                                } else {
                                    durationStartTimes = durationStartTimes + (event.id to recordDurationStart())
                                    toastRecordingStarted(context)
                                    showRecordingNotification(context, event.name, event.id.toInt())
                                }
                            } else {
                                recordPoint(scope, repository, event.id, context)
                            }
                        } else {
                            onEventClick(event.id, selectedTab.mode)
                        }
                    }
                )
            }
        }
    }

    if (showCreateDialog) {
        CreateEventDialog(
            repository = repository,
            onDismiss = { showCreateDialog = false },
            onCreated = { showCreateDialog = false }
        )
    }
}

@Composable
fun EventCard(event: EventEntity, isRecording: Boolean = false, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = event.name, style = MaterialTheme.typography.titleMedium)
                if (event.desc.isNotBlank()) {
                    Text(
                        text = event.desc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = stringResource(if (event.isDur) R.string.type_duration else R.string.type_point),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (isRecording) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = stringResource(R.string.rec_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CreateEventDialog(
    repository: DataRepository,
    onDismiss: () -> Unit,
    onCreated: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var isDur by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_event)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.event_name_hint)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text(stringResource(R.string.description_hint)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isDur, onCheckedChange = { isDur = it })
                    Text(stringResource(R.string.duration_type))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) {
                    scope.launch { repository.insertEvent(name, isDur, desc) }
                    onCreated()
                }
            }) { Text(stringResource(R.string.create)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}