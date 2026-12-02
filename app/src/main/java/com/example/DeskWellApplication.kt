package com.example

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.DeskWellDatabase
import com.example.data.DeskWellRepository
import com.example.engine.DeskWellAiService
import com.example.engine.EngineHeartbeatWorker
import com.example.engine.ReminderEngine
import com.example.engine.ReminderNotifications
import com.example.engine.VoicePlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class DeskWellApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var database: DeskWellDatabase
        private set
    lateinit var repository: DeskWellRepository
        private set
    lateinit var voicePlayer: VoicePlayer
        private set
    lateinit var notifications: ReminderNotifications
        private set
    lateinit var engine: ReminderEngine
        private set
    val aiService: DeskWellAiService by lazy { DeskWellAiService(this) }

    override fun onCreate() {
        super.onCreate()
        database = DeskWellDatabase.build(this)
        repository = DeskWellRepository(this, database.dao())
        voicePlayer = VoicePlayer(this, repository)
        notifications = ReminderNotifications(this).apply { ensureChannels() }
        engine = ReminderEngine(this, repository, voicePlayer, notifications)

        appScope.launch {
            repository.seedDefaultsIfNeeded()
            engine.tick()
            repository.runAutoBackupIfDue()
        }

        val heartbeat = PeriodicWorkRequestBuilder<EngineHeartbeatWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "deskwell_heartbeat",
            ExistingPeriodicWorkPolicy.KEEP,
            heartbeat,
        )
    }
}
