package top.lighilit.event_dater.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import top.lighilit.event_dater.R
import top.lighilit.event_dater.data.DataRepository
import top.lighilit.event_dater.data.EventDurationEntity
import top.lighilit.event_dater.data.EventEntity
import top.lighilit.event_dater.data.EventPointEntity
import top.lighilit.event_dater.data.ExportData
import java.io.BufferedReader
import java.io.InputStreamReader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    repository: DataRepository,
    showLogout: Boolean,
    onBack: () -> Unit,
    onLogout: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }

    val exportSuccessMsg = stringResource(R.string.export_success)
    val importSuccessMsg = stringResource(R.string.import_success)
    val exportFailedFmt = stringResource(R.string.export_failed)
    val importFailedFmt = stringResource(R.string.import_failed)

    fun hasData(): Boolean = kotlinx.coroutines.runBlocking {
        repository.exportData().events.isNotEmpty()
    }

    fun doImportJson(data: ExportData, append: Boolean) {
        scope.launch {
            try {
                if (append) repository.appendData(data) else repository.importData(data)
                message = importSuccessMsg
            } catch (e: Exception) {
                message = String.format(java.util.Locale.getDefault(), importFailedFmt, e.message ?: "")
            }
        }
    }

    fun doImportSqlite(uri: Uri, append: Boolean) {
        scope.launch {
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    repository.importSqlite(context, input, append)
                }
                message = importSuccessMsg
            } catch (e: Exception) {
                message = String.format(java.util.Locale.getDefault(), importFailedFmt, e.message ?: "")
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = exportToJson(repository.exportData())
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                    message = exportSuccessMsg
                } catch (e: Exception) {
                    message = String.format(java.util.Locale.getDefault(), exportFailedFmt, e.message ?: "")
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = context.contentResolver.openInputStream(uri)?.use {
                        BufferedReader(InputStreamReader(it)).readText()
                    } ?: throw IllegalStateException("Cannot read file")
                    val data = importFromJson(json)
                    if (hasData()) {
                        pendingImport = { append -> doImportJson(data, append) }
                    } else {
                        doImportJson(data, false)
                    }
                } catch (e: Exception) {
                    message = String.format(java.util.Locale.getDefault(), importFailedFmt, e.message ?: "")
                }
            }
        }
    }

    val exportSqliteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-sqlite3")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        repository.exportSqlite(context, out)
                    }
                    message = exportSuccessMsg
                } catch (e: Exception) {
                    message = String.format(java.util.Locale.getDefault(), exportFailedFmt, e.message ?: "")
                }
            }
        }
    }

    val importSqliteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            if (hasData()) {
                pendingImport = { append -> doImportSqlite(uri, append) }
            } else {
                doImportSqlite(uri, false)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            SectionHeader(stringResource(R.string.database_section))

            OutlinedButtonRow(stringResource(R.string.export_json)) { exportJsonLauncher.launch("event_dater_export.json") }
            OutlinedButtonRow(stringResource(R.string.import_json)) { importJsonLauncher.launch(arrayOf("application/json")) }
            OutlinedButtonRow(stringResource(R.string.export_sqlite)) { exportSqliteLauncher.launch("event_dater.db") }
            OutlinedButtonRow(stringResource(R.string.import_sqlite)) { importSqliteLauncher.launch(arrayOf("application/x-sqlite3", "application/octet-stream")) }

            message?.let { msg ->
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (msg == exportSuccessMsg || msg == importSuccessMsg)
                            MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(text = msg, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (showLogout) {
                SectionHeader(stringResource(R.string.account_section))
                OutlinedButtonRow(stringResource(R.string.logout)) { onLogout() }
            }
        }
    }

    pendingImport?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.import_conflict_title)) },
            text = { Text(stringResource(R.string.import_conflict_message)) },
            confirmButton = {
                TextButton(onClick = {
                    action(false)
                    pendingImport = null
                }) { Text(stringResource(R.string.import_overwrite)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        action(true)
                        pendingImport = null
                    }) { Text(stringResource(R.string.import_append)) }
                    TextButton(onClick = { pendingImport = null }) {
                        Text(stringResource(R.string.import_abort))
                    }
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(text = title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
private fun OutlinedButtonRow(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) { Text(label) }
}

private fun exportToJson(data: ExportData): String {
    val root = JSONObject()

    root.put("events", JSONArray().apply {
        data.events.forEach { e ->
            put(JSONObject().apply {
                put("id", e.id); put("name", e.name); put("isDur", e.isDur); put("desc", e.desc)
            })
        }
    })

    root.put("points", JSONArray().apply {
        data.points.forEach { p ->
            put(JSONObject().apply {
                put("id", p.id); put("eventId", p.eventId); put("date", p.date); put("time", p.time)
            })
        }
    })

    root.put("durations", JSONArray().apply {
        data.durations.forEach { d ->
            put(JSONObject().apply {
                put("id", d.id); put("eventId", d.eventId)
                put("date", d.date); put("time", d.time)
                put("dateEnd", d.dateEnd); put("timeEnd", d.timeEnd)
            })
        }
    })

    return root.toString(2)
}

private fun importFromJson(json: String): ExportData {
    val root = JSONObject(json)

    val events = root.getJSONArray("events").let { arr ->
        (0 until arr.length()).map { i ->
            arr.getJSONObject(i).let { o ->
                EventEntity(o.getLong("id"), o.getString("name"), o.getBoolean("isDur"), o.getString("desc"))
            }
        }
    }

    val points = root.getJSONArray("points").let { arr ->
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            EventPointEntity(o.getLong("id"), o.getLong("eventId"), o.getString("date"), o.getString("time"))
        }
    }

    val durations = root.getJSONArray("durations").let { arr ->
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            EventDurationEntity(
                o.getLong("id"), o.getLong("eventId"),
                o.getString("date"), o.getString("time"),
                o.getString("dateEnd"), o.getString("timeEnd")
            )
        }
    }

    return ExportData(events, points, durations)
}
