package com.example.services

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationDigestItem(
    val key: String,
    val appPackage: String,
    val title: String,
    val preview: String,
    val postTime: Long
)

/**
 * Opt-in Notification Listener storing only a small in-memory digest so Arthur can summarize
 * notifications when explicitly asked by the user. Excludes sensitive/OTP category alerts.
 */
class ArthurNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        refreshDigest()
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        refreshDigest()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        refreshDigest()
    }

    private fun refreshDigest() {
        val items = try {
            activeNotifications
                ?.filter { sbn ->
                    val flags = sbn.notification.flags
                    val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0
                    val isPrivate = sbn.notification.visibility == Notification.VISIBILITY_SECRET
                    !isOngoing && !isPrivate && sbn.packageName != packageName
                }
                ?.take(12)
                ?.mapNotNull { sbn ->
                    val extras = sbn.notification.extras
                    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                    val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
                    // Never surface one-time passwords or verification codes inside digest
                    if (OTP_PATTERN.containsMatchIn("$title $text")) return@mapNotNull null
                    if (title.isEmpty() && text.isEmpty()) return@mapNotNull null
                    NotificationDigestItem(
                        key = sbn.key,
                        appPackage = sbn.packageName,
                        title = title.take(80),
                        preview = text.take(160),
                        postTime = sbn.postTime
                    )
                }.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        _recentDigest.value = items
    }

    companion object {
        private val OTP_PATTERN = Regex("(?i)\\b(otp|verification code|one[- ]time password|security code|passcode)\\b")

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _recentDigest = MutableStateFlow<List<NotificationDigestItem>>(emptyList())
        val recentDigest: StateFlow<List<NotificationDigestItem>> = _recentDigest.asStateFlow()
    }
}
