package com.example.skupsie.session

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.*
import com.example.skupsie.MainActivity
import com.example.skupsie.SkupSieApplication
import kotlinx.coroutines.*

class FocusSessionService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var foregroundReady = false
    private var wakeLock: PowerManager.WakeLock? = null
    private val controller get() = (application as SkupSieApplication).dependencies.sessions
    override fun onBind(intent: Intent?) = null
    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("focus_session", "Sesja skupienia", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, FocusSessionService::class.java).setAction("STOP"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, "focus_session")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("SkupSię — trwa sesja")
            .setContentText("Otwórz aplikację, aby zobaczyć timer i dostępność monitorowania.")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null, "Przerwij", stop).build()).build()
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(41, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(41, notification)
            foregroundReady = true
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SkupSie:session").apply {
                    setReferenceCounted(false); acquire(24 * 60 * 60 * 1000L + 60_000L)
                }
        } catch (_: RuntimeException) { foregroundReady = false; controller.startupFailed(); stopSelf() }
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!foregroundReady) { stopSelf(); return START_NOT_STICKY }
        if (intent?.action == "STOP") {
            scope.launch { controller.stop(); if (controller.state.value.row == null || controller.state.value.finished) stopSelf() }
        } else {
            val uid = intent?.getStringExtra("uid")
            if (uid == null) stopSelf()
            else scope.launch {
                try {
                    controller.begin(uid, intent.getStringExtra("task"), intent.getIntExtra("minutes", 25),
                        intent.getBooleanExtra("strict", false), intent.getBooleanExtra("sound", true), intent.getStringExtra("requestKey").orEmpty())
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { controller.startupFailed(); stopSelf() }
            }
        }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        controller.serviceStopped()
        if (wakeLock?.isHeld == true) wakeLock?.release()
        scope.cancel()
        super.onDestroy()
    }
}
