package com.personal.voiceassistant.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.personal.voiceassistant.data.ReminderScheduler
import com.personal.voiceassistant.data.ReminderStore
import com.personal.voiceassistant.data.ScheduledReminder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF38BDF8),
                    background = Color(0xFF0A0F1A),
                    surface = Color(0xFF131C2E)
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HomeScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen() {
    val context = LocalContext.current
    var reminders by remember { mutableStateOf(ReminderStore.loadAll(context)) }
    var title by remember { mutableStateOf("") }
    var minutesAhead by remember { mutableStateOf("15") }
    var showKeyDialog by remember { mutableStateOf(false) }
    var apiKeyInput by remember { mutableStateOf(ReminderStore.getApiKey(context)) }

    val fmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("VoiceAgent") },
                actions = {
                    IconButton(onClick = { showKeyDialog = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "API Settings")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize()
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("What should I call you about?") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = minutesAhead,
                    onValueChange = { minutesAhead = it.filter(Char::isDigit) },
                    label = { Text("In mins") },
                    modifier = Modifier.width(110.dp)
                )
                Button(
                    onClick = {
                        if (title.isBlank()) return@Button
                        val mins = minutesAhead.toLongOrNull() ?: 15L
                        val item = ScheduledReminder(
                            id = ReminderStore.nextId(context),
                            title = title.trim(),
                            spokenMessage = title.trim(),
                            triggerAtMillis = System.currentTimeMillis() + mins * 60_000L
                        )
                        ReminderStore.upsert(context, item)
                        ReminderScheduler.schedule(context, item)
                        reminders = ReminderStore.loadAll(context)
                        title = ""
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Schedule Call")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    val testItem = ScheduledReminder(
                        id = ReminderStore.nextId(context),
                        title = "Test call from VoiceAgent",
                        spokenMessage = "This is your test call. Lock your screen to see it wake up!",
                        triggerAtMillis = System.currentTimeMillis() + 10_000L
                    )
                    ReminderStore.upsert(context, testItem)
                    ReminderScheduler.schedule(context, testItem)
                    reminders = ReminderStore.loadAll(context)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Test Call in 10 Seconds")
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text("Scheduled Calls", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(reminders, key = { it.id }) { item ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .padding(14.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (item.isDone) "${item.title} (Done)" else item.title,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = fmt.format(Date(item.triggerAtMillis)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            IconButton(onClick = {
                                ReminderScheduler.cancel(context, item.id)
                                ReminderStore.delete(context, item.id)
                                reminders = ReminderStore.loadAll(context)
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showKeyDialog) {
        AlertDialog(
            onDismissRequest = { showKeyDialog = false },
            title = { Text("Gemini API Key") },
            text = {
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("Paste key from AI Studio") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    ReminderStore.saveApiKey(context, apiKeyInput)
                    showKeyDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showKeyDialog = false }) { Text("Cancel") }
            }
        )
    }
}
