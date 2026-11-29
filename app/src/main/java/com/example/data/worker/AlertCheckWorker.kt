package com.example.data.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.core.Brand
import com.example.domain.repository.AlertsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class AlertCheckWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val alertsRepository: AlertsRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        // Fast exit with zero network activity when user has no active alert rules
        if (!alertsRepository.hasEnabledRules()) {
            return Result.success()
        }

        val summary = alertsRepository.checkAllEnabledRules().getOrElse {
            return if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.success()
        }
        if (summary.checkedCount == 0 && summary.migratedCount == 0 && summary.failedCount > 0) {
            return if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.success()
        }
        val totalNew = summary.totalNewOffers
        // Silent mode: if no new vacancies found, do not post any notification
        if (totalNew <= 0) return Result.success()

        val firstMatch = summary.matches.first()
        postNotification(
            totalNew = totalNew,
            firstRuleName = firstMatch.first.name,
            firstTitle = firstMatch.second.firstOrNull()?.title.orEmpty()
        )
        return Result.success()
    }

    private fun postNotification(totalNew: Int, firstRuleName: String, firstTitle: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Alertas de empleo",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifica cuando aparecen nuevas vacantes que coinciden con tus reglas"
            }
            manager.createNotificationChannel(channel)
        }

        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (totalNew == 1) {
            "1 nueva vacante en $firstRuleName"
        } else {
            "$totalNew nuevas vacantes encontradas"
        }
        val body = if (firstTitle.isNotBlank()) {
            "$firstTitle · Toca para revisar en ${Brand.APP_NAME}"
        } else {
            "Revisa tus alertas activas en ${Brand.APP_NAME}"
        }

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val WORK_NAME = "empleoec_hourly_alert_check"
        private const val CHANNEL_ID = "empleoec_alerts_channel"
        private const val NOTIFICATION_ID = 2059
        private const val MAX_RETRY_ATTEMPTS = 2
    }
}
