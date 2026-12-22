package com.globaledunews.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.globaledunews.data.local.dao.ArticleDao
import com.globaledunews.data.preferences.UserPreferencesRepository
import com.globaledunews.notifications.NotificationHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

@HiltWorker
class DailyDigestWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val articleDao: ArticleDao,
    private val preferencesRepository: UserPreferencesRepository
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = preferencesRepository.preferencesFlow.first()
        if (!prefs.dailyDigestEnabled) return Result.success()
        if (NotificationHelper.isInQuietHours(prefs.quietHoursStart, prefs.quietHoursEnd)) {
            return Result.success()
        }

        val since24h = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(24)
        val topStories = articleDao.observeDailyDigest(since24h, limit = 5).first()
        if (topStories.isEmpty()) return Result.success()

        val lead = topStories.first()
        val summaryLine = "${lead.title} (+${(topStories.size - 1).coerceAtLeast(0)} more verified updates)"
        NotificationHelper.showStoryNotification(
            context = applicationContext,
            channelId = NotificationHelper.CHANNEL_DIGEST,
            notificationId = 9001,
            title = "Daily Education Digest",
            body = summaryLine,
            articleId = lead.id
        )
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "global_edu_news_daily_digest"

        fun schedule(context: Context, targetHour: Int) {
            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, targetHour.coerceIn(0, 23))
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
            }
            val initialDelayMs = (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)

            val request = PeriodicWorkRequestBuilder<DailyDigestWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
