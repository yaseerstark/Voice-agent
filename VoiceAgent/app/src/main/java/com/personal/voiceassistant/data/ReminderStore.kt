package com.personal.voiceassistant.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ScheduledReminder(
    val id: Int,
    val title: String,
    val spokenMessage: String,
    val triggerAtMillis: Long,
    val isDone: Boolean = false
)

object ReminderStore {
    private const val PREFS = "voice_agent_prefs"
    private const val KEY_LIST = "reminders_json"
    private const val KEY_API_KEY = "gemini_api_key"
    private const val KEY_NEXT_ID = "next_id"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun saveApiKey(context: Context, key: String) {
        prefs(context).edit().putString(KEY_API_KEY, key.trim()).apply()
    }

    fun getApiKey(context: Context): String = prefs(context).getString(KEY_API_KEY, "") ?: ""

    fun nextId(context: Context): Int {
        val current = prefs(context).getInt(KEY_NEXT_ID, 100)
        prefs(context).edit().putInt(KEY_NEXT_ID, current + 1).apply()
        return current
    }

    fun loadAll(context: Context): List<ScheduledReminder> {
        val raw = prefs(context).getString(KEY_LIST, "[]") ?: "[]"
        val arr = JSONArray(raw)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    ScheduledReminder(
                        id = obj.getInt("id"),
                        title = obj.getString("title"),
                        spokenMessage = obj.getString("spokenMessage"),
                        triggerAtMillis = obj.getLong("triggerAtMillis"),
                        isDone = obj.optBoolean("isDone", false)
                    )
                )
            }
        }.sortedBy { it.triggerAtMillis }
    }

    fun upsert(context: Context, reminder: ScheduledReminder) {
        val updated = loadAll(context).filterNot { it.id == reminder.id } + reminder
        saveList(context, updated)
    }

    fun markDone(context: Context, id: Int) {
        val updated = loadAll(context).map {
            if (it.id == id) it.copy(isDone = true) else it
        }
        saveList(context, updated)
    }

    fun delete(context: Context, id: Int) {
        val updated = loadAll(context).filterNot { it.id == id }
        saveList(context, updated)
    }

    private fun saveList(context: Context, items: List<ScheduledReminder>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("spokenMessage", item.spokenMessage)
                    put("triggerAtMillis", item.triggerAtMillis)
                    put("isDone", item.isDone)
                }
            )
        }
        prefs(context).edit().putString(KEY_LIST, arr.toString()).apply()
    }
}
