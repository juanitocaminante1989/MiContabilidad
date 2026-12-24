package com.micontabilidad.android

import com.micontabilidad.domain.usecase.ObserveLedgersUseCase
import com.micontabilidad.domain.usecase.ObserveAppSettingsUseCase
import com.micontabilidad.domain.model.AppLanguage
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.micontabilidad.app.presentation.format.ReminderFormat
import com.micontabilidad.domain.usecase.ObserveRemindersUseCase
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Una vez al día avisa de los pagos que vencen pronto y de los presupuestos en alerta. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {

    private val observeReminders: ObserveRemindersUseCase by inject()
    private val observeLedgers: ObserveLedgersUseCase by inject()
    private val observeSettings: ObserveAppSettingsUseCase by inject()

    override suspend fun doWork(): Result {
        val settings = observeSettings().first()
        if (!settings.notificationsEnabled) return Result.success()
        val ledgers = observeLedgers().first()
        val lines = ledgers.flatMap { ledger ->
            ReminderFormat.lines(
                reminders = observeReminders(ledger.id).first(),
                language = settings.language,
                ledgerName = ledger.name.takeIf { ledgers.size > 1 },
            )
        }
        if (lines.isNotEmpty() && canNotify()) notify(lines, settings.language)
        return Result.success()
    }

    private fun canNotify() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    private fun notify(lines: List<String>, language: AppLanguage) {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                ReminderFormat.channelName(language),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = ReminderFormat.channelDescription(language) },
        )
        val open = PendingIntent.getActivity(
            applicationContext,
            0,
            Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val style = NotificationCompat.InboxStyle().also { inbox -> lines.forEach(inbox::addLine) }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(ReminderFormat.title(language))
            .setContentText(lines.first())
            .setStyle(style)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val CHANNEL_ID = "reminders"
        private const val NOTIFICATION_ID = 1
        private const val WORK_NAME = "daily-reminders"
        private const val HOUR_OF_DAY = 9

        /** Programa el aviso diario a las 9:00 (hora local); si ya está programado no lo duplica. */
        fun schedule(context: Context) {
            val now = Calendar.getInstance()
            val next = (now.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, HOUR_OF_DAY)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
            }
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(next.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
