package com.globaledunews.notifications

import com.globaledunews.data.preferences.UserPreferencesRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class EduNewsMessagingService : FirebaseMessagingService() {

    @Inject lateinit var preferencesRepository: UserPreferencesRepository

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val channel = data["channel"] ?: NotificationHelper.CHANNEL_BREAKING
        val title = message.notification?.title ?: data["title"] ?: return
        val body = message.notification?.body ?: data["body"] ?: ""
        val articleId = data["articleId"]

        CoroutineScope(Dispatchers.IO).launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            if (NotificationHelper.isInQuietHours(prefs.quietHoursStart, prefs.quietHoursEnd)) {
                return@launch
            }
            val allowed = when (channel) {
                NotificationHelper.CHANNEL_BREAKING -> prefs.breakingAlertsEnabled
                NotificationHelper.CHANNEL_DIGEST -> prefs.dailyDigestEnabled
                NotificationHelper.CHANNEL_POLICY -> prefs.policyAlertsEnabled
                else -> true
            }
            if (allowed) {
                NotificationHelper.showStoryNotification(
                    context = applicationContext,
                    channelId = channel,
                    notificationId = (articleId ?: title).hashCode(),
                    title = title,
                    body = body,
                    articleId = articleId
                )
            }
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // Token can be forwarded to optional backend if user subscribes to institution alerts.
    }
}
