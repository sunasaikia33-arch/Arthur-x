package com.example.data.ai

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import com.example.data.memory.MemoryEntry
import com.example.data.prefs.AssistantLanguage
import java.util.Locale
import kotlin.math.round

/**
 * Offline local intent & memory recall provider.
 * Executes real Android intents (alarms, timers, app launches) and searches local Room vector memory
 * with zero network dependency.
 *
 * TODO (Offline SLM Integration): Wire quantized local model weights (e.g., Gemma 3 1B IT int4
 * via MediaPipe LLM Inference or llama.cpp Android JNI) from app-private storage:
 *   val modelPath = File(context.filesDir, "models/arthur-slm-q4.task")
 */
class OfflineIntentProvider(private val context: Context) : OfflineProvider {

    fun looksLikeLocalIntent(prompt: String): Boolean {
        val lower = prompt.lowercase(Locale.ROOT).trim()
        return lower.startsWith("set alarm") ||
            lower.startsWith("alarm for") ||
            lower.startsWith("wake me") ||
            lower.startsWith("set timer") ||
            lower.startsWith("timer for") ||
            lower.startsWith("start timer") ||
            lower.startsWith("open ") ||
            lower.startsWith("launch ") ||
            MATH_REGEX.matches(lower)
    }

    override suspend fun handleOffline(
        userPrompt: String,
        language: AssistantLanguage,
        contextMemories: List<MemoryEntry>
    ): OfflineResult {
        val trimmed = userPrompt.trim()
        val lower = trimmed.lowercase(Locale.ROOT)

        // 1. Alarm intent
        if (lower.contains("alarm") || lower.startsWith("wake me")) {
            val match = TIME_REGEX.find(lower)
            if (match != null) {
                var hour = match.groupValues[1].toIntOrNull() ?: 7
                val minute = match.groupValues[2].toIntOrNull() ?: 0
                val meridiem = match.groupValues[3].lowercase(Locale.ROOT)
                if (meridiem == "pm" && hour in 1..11) hour += 12
                if (meridiem == "am" && hour == 12) hour = 0
                hour = hour.coerceIn(0, 23)
                val launched = launchAlarm(hour, minute, "Arthur Alarm")
                val timeStr = String.format(Locale.US, "%02d:%02d", hour, minute)
                return OfflineResult.Handled(
                    replyText = if (launched) {
                        localizedAlarmReply(language, timeStr)
                    } else {
                        "I couldn't open a Clock app on this device to set an alarm for $timeStr."
                    },
                    actionLabel = "Alarm · $timeStr",
                    badge = "Offline Intent"
                )
            }
        }

        // 2. Timer intent
        if (lower.contains("timer")) {
            val match = TIMER_REGEX.find(lower)
            if (match != null) {
                val amount = match.groupValues[1].toIntOrNull() ?: 1
                val unit = match.groupValues[2]
                val seconds = when {
                    unit.startsWith("h") -> amount * 3600
                    unit.startsWith("m") -> amount * 60
                    else -> amount
                }
                val launched = launchTimer(seconds, "Arthur Timer")
                return OfflineResult.Handled(
                    replyText = if (launched) {
                        "Timer started for **$amount $unit** using your device Clock."
                    } else {
                        "No Clock app responded to the timer request for $amount $unit."
                    },
                    actionLabel = "Timer · $amount $unit",
                    badge = "Offline Intent"
                )
            }
        }

        // 3. App launcher intent
        if (lower.startsWith("open ") || lower.startsWith("launch ")) {
            val appName = lower.removePrefix("open ").removePrefix("launch ").trim()
            val launched = tryLaunchAppByName(appName)
            if (launched != null) {
                return OfflineResult.Handled(
                    replyText = "Opening **$launched**.",
                    actionLabel = "Launch · $launched",
                    badge = "Offline Intent"
                )
            }
        }

        // 4. Safe offline arithmetic
        val mathResult = trySimpleMath(lower)
        if (mathResult != null) {
            return OfflineResult.Handled(
                replyText = "**Result:** `$mathResult`",
                actionLabel = "Local Math",
                badge = "Offline Calc"
            )
        }

        // 5. Fallback offline vector memory recall (never fabricates LLM reasoning)
        val recallText = if (contextMemories.isNotEmpty()) {
            buildString {
                appendLine("I'm currently in **Offline Local** mode (no cloud LLM connected). Here are the closest matches from your persistent local memory:")
                appendLine()
                contextMemories.forEach { m ->
                    appendLine("• **${m.title}** — ${m.content}")
                }
                appendLine()
                append("*(Local SLM weights via MediaPipe / llama.cpp are not yet loaded. Switch to Auto Hybrid or Online Cloud when connected for full reasoning.)*")
            }
        } else {
            buildString {
                appendLine("I'm currently in **Offline Local** mode.")
                appendLine("• No matching notes were found in your local memory store.")
                appendLine("• Available offline actions: **Set alarm 7:30 am**, **Set timer 10 minutes**, **Open Camera**, or quick math (e.g., `24 * 16`).")
                appendLine()
                append("*(Connect to the internet for Gemini responses, or load quantized local model weights in a future update.)*")
            }
        }
        return OfflineResult.NotLocalIntent(fallbackReply = recallText, badge = "Offline Memory")
    }

    private fun localizedAlarmReply(language: AssistantLanguage, timeStr: String): String =
        when (language) {
            AssistantLanguage.HINDI -> "**$timeStr** के लिए अलार्म सेट करने का अनुरोध Clock ऐप को भेज दिया गया है।"
            AssistantLanguage.ASSAMESE -> "**$timeStr** বজাত এলাৰ্ম ছেট কৰিবলৈ Clock এপ খোলা হৈছে।"
            else -> "Setting an alarm for **$timeStr** in your Clock app."
        }

    private fun launchAlarm(hour: Int, minute: Int, message: String): Boolean {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, message)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun launchTimer(seconds: Int, message: String): Boolean {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, message)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun tryLaunchAppByName(targetName: String): String? {
        if (targetName.isBlank()) return null
        return try {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps = pm.queryIntentActivities(mainIntent, 0)
            val match = apps.firstOrNull {
                val label = it.loadLabel(pm).toString().lowercase(Locale.ROOT)
                label == targetName || label.contains(targetName)
            } ?: return null
            val launchIntent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) } ?: return null
            context.startActivity(launchIntent)
            match.loadLabel(pm).toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun trySimpleMath(input: String): String? {
        val m = MATH_REGEX.matchEntire(input) ?: return null
        val a = m.groupValues[1].toDoubleOrNull() ?: return null
        val op = m.groupValues[2]
        val b = m.groupValues[3].toDoubleOrNull() ?: return null
        val result = when (op) {
            "+" -> a + b
            "-" -> a - b
            "*", "x" -> a * b
            "/" -> if (b != 0.0) a / b else return "Cannot divide by zero"
            else -> return null
        }
        return if (result % 1.0 == 0.0) result.toLong().toString()
        else (round(result * 10000.0) / 10000.0).toString()
    }

    companion object {
        private val TIME_REGEX = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?")
        private val TIMER_REGEX = Regex("(\\d+)\\s*(hour|hours|hr|hrs|minute|minutes|min|mins|second|seconds|sec|secs)")
        private val MATH_REGEX = Regex("^\\s*(?:what\\s+is\\s+|calculate\\s+)?(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/x])\\s*(-?\\d+(?:\\.\\d+)?)\\s*\\??\\s*$")
    }
}
