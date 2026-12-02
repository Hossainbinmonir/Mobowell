package com.example.engine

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
import com.example.MainActivity
import com.example.R
import com.example.domain.ActiveDelivery
import com.example.domain.EventAction

class ReminderNotifications(private val context: Context) {

    fun ensureChannels() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            context.getString(R.string.notification_channel_reminders_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_reminders_desc)
        }
        val statusChannel = NotificationChannel(
            CHANNEL_STATUS,
            context.getString(R.string.notification_channel_status_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_status_desc)
        }
        nm.createNotificationChannel(reminderChannel)
        nm.createNotificationChannel(statusChannel)
    }

    fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun showReminderNotification(active: ActiveDelivery) {
        if (!hasNotificationPermission()) return
        val items = active.items
        if (items.isEmpty()) return

        val title = items.joinToString(" + ") { it.name }
        val body = if (items.size == 1) {
            items[0].message
        } else {
            items.joinToString("\n") { "• ${it.name}: ${it.message}" }
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            1001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)

        val primary = items.first()
        val snoozeMin = primary.snoozeOptions.firstOrNull() ?: 5
        builder.addAction(
            0,
            context.getString(R.string.action_done),
            actionPendingIntent(primary.occurrenceId, primary.reminderId, EventAction.DONE, null, 2001),
        )
        builder.addAction(
            0,
            "${context.getString(R.string.action_snooze)} ${snoozeMin}m",
            actionPendingIntent(primary.occurrenceId, primary.reminderId, EventAction.SNOOZED, snoozeMin, 2002),
        )
        builder.addAction(
            0,
            context.getString(R.string.action_skip),
            actionPendingIntent(primary.occurrenceId, primary.reminderId, EventAction.SKIPPED, null, 2003),
        )

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_REMINDER, builder.build())
    }

    fun cancelReminderNotification() {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_REMINDER)
    }

    fun showStatusNotification(title: String, body: String, id: Int = NOTIFICATION_ID_STATUS) {
        if (!hasNotificationPermission()) return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            1002,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    private fun actionPendingIntent(
        occurrenceId: String,
        reminderId: String,
        action: EventAction,
        snoozeMinutes: Int?,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            putExtra(NotificationActionReceiver.EXTRA_OCCURRENCE_ID, occurrenceId)
            putExtra(NotificationActionReceiver.EXTRA_REMINDER_ID, reminderId)
            putExtra(NotificationActionReceiver.EXTRA_ACTION, action.wire)
            if (snoozeMinutes != null) {
                putExtra(NotificationActionReceiver.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            }
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_REMINDERS = "deskwell_reminders"
        const val CHANNEL_STATUS = "deskwell_status"
        const val NOTIFICATION_ID_REMINDER = 4101
        const val NOTIFICATION_ID_STATUS = 4102
    }
}
