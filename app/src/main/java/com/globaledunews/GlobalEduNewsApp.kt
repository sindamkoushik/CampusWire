package com.globaledunews

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.globaledunews.data.preferences.UserPreferencesRepository
import com.globaledunews.notifications.NotificationHelper
import com.globaledunews.worker.DailyDigestWorker
import com.globaledunews.worker.NewsSyncWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class GlobalEduNewsApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var preferencesRepository: UserPreferencesRepository

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        CoroutineScope(Dispatchers.IO).launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            NewsSyncWorker.schedule(
                context = this@GlobalEduNewsApp,
                intervalHours = prefs.syncIntervalHours,
                wifiOnly = prefs.wifiOnlySync
            )
            if (prefs.dailyDigestEnabled) {
                DailyDigestWorker.schedule(this@GlobalEduNewsApp, prefs.dailyDigestHour)
            }
        }
    }
}
