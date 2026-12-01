package com.zykrave.wifumi.service

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.zykrave.wifumi.WifumiApplication
import com.zykrave.wifumi.data.network.SpeedTestConfig
import com.zykrave.wifumi.domain.model.SpeedTestProviderId
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Optional WorkManager scheduled speed test worker — strictly OFF by default, runs only on
 * unmetered Wi-Fi when explicitly enabled by the user in Settings.
 */
class ScheduledSpeedTestWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as? WifumiApplication)?.container ?: return Result.failure()
        val prefs = container.preferencesRepository.preferencesFlow.first()
        if (!prefs.scheduledSpeedTestEnabled) return Result.success()
        if (prefs.provider == SpeedTestProviderId.MLAB_NDT7 && !prefs.mlabDisclosureAccepted) {
            return Result.success()
        }

        val snap = container.networkMonitor.captureSnapshot()
        if (!snap.internetValidated || snap.isMetered) {
            return Result.retry()
        }

        return runCatching {
            val summary = container.speedTestEngine.runSpeedTest(
                config = SpeedTestConfig(
                    provider = prefs.provider,
                    parallelStreams = prefs.parallelStreams,
                    phaseDurationSeconds = prefs.testDurationSeconds,
                    customDownloadUrl = prefs.customDownloadUrl,
                    customUploadUrl = prefs.customUploadUrl,
                    connectionType = snap.transportType,
                    networkLabel = snap.ssid ?: snap.transportType
                ),
                onProgress = {}
            )
            container.historyRepository.saveSpeedTest(summary)
            Result.success()
        }.getOrElse { Result.retry() }
    }

    companion object {
        private const val WORK_NAME = "wifumi_scheduled_speed_test"

        fun setScheduled(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (enabled) {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.UNMETERED)
                    .setRequiresBatteryNotLow(true)
                    .build()
                val req = PeriodicWorkRequestBuilder<ScheduledSpeedTestWorker>(6, TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .build()
                wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
            } else {
                wm.cancelUniqueWork(WORK_NAME)
            }
        }
    }
}
