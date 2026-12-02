package com.example.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.DeskWellApplication
import com.example.domain.EventAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as DeskWellApplication
        CoroutineScope(Dispatchers.Default).launch {
            try {
                app.engine.tick()
            } finally {
                pending.finish()
            }
        }
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val occurrenceId = intent.getStringExtra(EXTRA_OCCURRENCE_ID) ?: return
        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID) ?: return
        val actionWire = intent.getStringExtra(EXTRA_ACTION) ?: return
        val action = EventAction.entries.firstOrNull { it.wire == actionWire } ?: return
        val snoozeMin = if (intent.hasExtra(EXTRA_SNOOZE_MINUTES)) {
            intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 5)
        } else {
            null
        }

        val pending = goAsync()
        val app = context.applicationContext as DeskWellApplication
        CoroutineScope(Dispatchers.Default).launch {
            try {
                app.engine.act(occurrenceId, reminderId, action, snoozeMin)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_OCCURRENCE_ID = "occurrence_id"
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val EXTRA_ACTION = "action"
        const val EXTRA_SNOOZE_MINUTES = "snooze_minutes"
    }
}

class BootAndTimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as DeskWellApplication
        CoroutineScope(Dispatchers.Default).launch {
            try {
                app.engine.tick()
            } finally {
                pending.finish()
            }
        }
    }
}

class EngineHeartbeatWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as DeskWellApplication
        app.engine.tick()
        app.repository.runAutoBackupIfDue()
        return Result.success()
    }
}
