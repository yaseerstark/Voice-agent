package com.personal.voiceassistant.ui

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.personal.voiceassistant.ai.GeminiClient
import com.personal.voiceassistant.data.ReminderScheduler
import com.personal.voiceassistant.data.ReminderStore
import com.personal.voiceassistant.data.ScheduledReminder
import kotlinx.coroutines.launch
import java.util.Locale

class ReminderCallActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ringtone: Ringtone? = null
    private var reminderId: Int = 0
    private var reminderTitle: String = "Reminder"
    private var reminderMessage: String = ""

    private val statusText = mutableStateOf("Incoming Reminder Call...")
    private val aiReplyText = mutableStateOf("")

    private val voiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            .orEmpty()
        if (spoken.isNotBlank()) {
            handleUserSpeech(spoken)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        reminderId = intent.getIntExtra(ReminderScheduler.EXTRA_ID, 0)
        reminderTitle = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "Reminder"
        reminderMessage = intent.getStringExtra(ReminderScheduler.EXTRA_MESSAGE) ?: reminderTitle

        tts = TextToSpeech(this, this)
        startRinging()

        setContent {
            val status by statusText
            val reply by aiReplyText
            CallScreen(
                title = reminderTitle,
                status = status,
                reply = reply,
                onAnswerTalk = {
                    stopRinging()
                    statusText.value = "Listening..."
                    speakOut("Hey, quick reminder: $reminderMessage. What would you like to do?")
                    launchVoiceInput()
                },
                onSnooze = {
                    snoozeMinutes(10)
                },
                onDismiss = {
                    stopRinging()
                    ReminderStore.markDone(this, reminderId)
                    clearNotification()
                    finish()
                }
            )
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.getDefault()
        }
    }

    private fun startRinging() {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        ringtone = RingtoneManager.getRingtone(this, uri)?.also {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) it.isLooping = true
            it.play()
        }
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 500), 0))
        }
    }

    private fun stopRinging() {
        ringtone?.stop()
        (getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.cancel()
    }

    private fun speakOut(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "voice_agent_utterance")
    }

    private fun launchVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say 'snooze 10 minutes', 'done', or ask a question")
        }
        runCatching { voiceLauncher.launch(intent) }
    }

    private fun handleUserSpeech(spoken: String) {
        val lower = spoken.lowercase()
        when {
            lower.contains("snooze") -> {
                val mins = Regex("\\d+").find(lower)?.value?.toIntOrNull() ?: 10
                snoozeMinutes(mins)
            }
            lower.contains("done") || lower.contains("complete") || lower.contains("dismiss") -> {
                ReminderStore.markDone(this, reminderId)
                speakOut("Marked as done.")
                clearNotification()
                finish()
            }
            else -> {
                statusText.value = "You said: \"$spoken\""
                lifecycleScope.launch {
                    val reply = GeminiClient.ask(ReminderStore.getApiKey(this@ReminderCallActivity), reminderTitle, spoken)
                    aiReplyText.value = reply
                    speakOut(reply)
                }
            }
        }
    }

    private fun snoozeMinutes(minutes: Int) {
        stopRinging()
        clearNotification()
        val nextTime = System.currentTimeMillis() + minutes * 60_000L
        val snoozed = ScheduledReminder(
            id = reminderId,
            title = reminderTitle,
            spokenMessage = reminderMessage,
            triggerAtMillis = nextTime
        )
        ReminderStore.upsert(this, snoozed)
        ReminderScheduler.schedule(this, snoozed)
        speakOut("Snoozed for $minutes minutes.")
        finish()
    }

    private fun clearNotification() {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(reminderId)
    }

    override fun onDestroy() {
        stopRinging()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun CallScreen(
    title: String,
    status: String,
    reply: String,
    onAnswerTalk: () -> Unit,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0F1A))
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(40.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = status, color = Color(0xFF7DD3FC), fontSize = 15.sp)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "VoiceAgent",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                color = Color(0xFFE2E8F0),
                fontSize = 22.sp,
                textAlign = TextAlign.Center
            )
            if (reply.isNotBlank()) {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = reply,
                    color = Color(0xFF93C5FD),
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 36.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(68.dp)
                    .background(Color(0xFFDC2626), CircleShape)
            ) {
                Icon(Icons.Default.CallEnd, contentDescription = "Done", tint = Color.White)
            }
            IconButton(
                onClick = onSnooze,
                modifier = Modifier
                    .size(68.dp)
                    .background(Color(0xFFD97706), CircleShape)
            ) {
                Icon(Icons.Default.Snooze, contentDescription = "Snooze 10m", tint = Color.White)
            }
            IconButton(
                onClick = onAnswerTalk,
                modifier = Modifier
                    .size(68.dp)
                    .background(Color(0xFF16A34A), CircleShape)
            ) {
                Icon(Icons.Default.Call, contentDescription = "Answer & Talk", tint = Color.White)
            }
        }
    }
}
