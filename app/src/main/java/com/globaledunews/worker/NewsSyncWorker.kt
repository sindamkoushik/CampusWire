package com.globaledunews.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.globaledunews.data.local.entity.VerificationStatus
import com.globaledunews.data.preferences.UserPreferencesRepository
import com.globaledunews.data.repository.NewsRepository
import com.globaledunews.notifications.NotificationHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

@HiltWorker
class NewsSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val repository: NewsRepository,
    private val preferencesRepository: UserPreferencesRepository
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val report = repository.refreshNews()
            val prefs = preferencesRepository.preferencesFlow.first()

            if (report.newPrimaryArticles.isNotEmpty() &&
                !NotificationHelper.isInQuietHours(prefs.quietHoursStart, prefs.quietHoursEnd)
            ) {
                val topVerified = report.newPrimaryArticles
                    .firstOrNull { it.verificationStatus == VerificationStatus.VERIFIED }

                if (topVerified != null) {
                    val isPolicy = topVerified.categoryTags.any {
                        it.equals("Policy", true) || it.equals("Accreditation", true)
                    }
                    val isUrgent = topVerified.categoryTags.any {
                        it.equals("Exam Results", true) || it.equals("Campus", true)
                    }

                    when {
                        isPolicy && prefs.policyAlertsEnabled -> {
                            NotificationHelper.showStoryNotification(
                                context = applicationContext,
                                channelId = NotificationHelper.CHANNEL_POLICY,
                                notificationId = topVerified.id.hashCode(),
                                title = "Policy Update • ${topVerified.sourceName}",
                                body = topVerified.title,
                                articleId = topVerified.id
                            )
                        }
                        (isUrgent || report.newPrimaryStories >= 3) && prefs.breakingAlertsEnabled -> {
                            NotificationHelper.showStoryNotification(
                                context = applicationContext,
                                channelId = NotificationHelper.CHANNEL_BREAKING,
                                notificationId = topVerified.id.hashCode(),
                                title = topVerified.sourceName,
                                body = topVerified.title,
                                articleId = topVerified.id
                            )
                        }
                    }
                }
            }
            Result.success()
        }.getOrElse {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val WORK_NAME = "global_edu_news_periodic_sync"

        fun schedule(context: Context, intervalHours: Int, wifiOnly: Boolean) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<NewsSyncWorker>(
                repeatInterval = intervalHours.coerceAtLeast(1).toLong(),
                repeatIntervalTimeUnit = TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
