package com.personal.voiceassistant.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.personal.voiceassistant.data.ReminderScheduler
import com.personal.voiceassistant.data.ReminderStore

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val now = System.currentTimeMillis()
            ReminderStore.loadAll(context)
                .filter { !it.isDone && it.triggerAtMillis > now }
                .forEach { ReminderScheduler.schedule(context, it) }
        }
    }
}
