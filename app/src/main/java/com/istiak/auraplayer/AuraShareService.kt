package com.istiak.auraplayer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Lightweight Foreground Service (`dataSync`) that hosts [WifiTransferServer] along with its
 * `PARTIAL_WAKE_LOCK` and `WifiLock` so Aura Share keeps serving and receiving Movies smoothly
 * while the user switches apps or turns off the phone screen.
 */
class AuraShareService : Service() {

    private var observerScope: CoroutineScope? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_AURA_SHARE) {
            stopServerAndForeground()
            return START_NOT_STICKY
        }

        val forceRestart = intent?.getBooleanExtra(EXTRA_FORCE_RESTART, false) == true
        ensureNotificationChannel()

        val server = WifiTransferServer.getSharedInstance(applicationContext)
        val currentState = server.uiState.value
        val initialContentText = if (
            currentState.status == WifiTransferServerStatus.ACTIVE &&
            currentState.serverUrl.isNotBlank()
        ) {
            "Serving Movies at ${currentState.serverUrl}"
        } else {
            "Starting local Wi-Fi transfer server..."
        }

        // Promote to foreground immediately to comply with Android 8+/14+ startForeground timing
        startForegroundCompat(buildOngoingNotification(initialContentText))
        _isWifiServerRunning.value = true

        // Synchronously transitions server state to STARTING (or keeps ACTIVE) before observing
        server.start(forceRestart = forceRestart)
        startObservingServerState(server)

        return START_NOT_STICKY
    }

    private fun startObservingServerState(server: WifiTransferServer) {
        observerScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        observerScope = scope
        scope.launch {
            server.uiState.collect { state ->
                when (state.status) {
                    WifiTransferServerStatus.ACTIVE -> {
                        _isWifiServerRunning.value = true
                        val text = if (state.serverUrl.isNotBlank()) {
                            "Serving Movies at ${state.serverUrl}"
                        } else {
                            "Serving Movies over local Wi-Fi"
                        }
                        updateNotification(text)
                    }
                    WifiTransferServerStatus.STARTING -> {
                        _isWifiServerRunning.value = true
                        updateNotification("Starting local Wi-Fi transfer server...")
                    }
                    WifiTransferServerStatus.NO_WIFI,
                    WifiTransferServerStatus.ERROR -> {
                        // Leave the error / no-Wi-Fi state visible in WifiTransferSheet for Retry,
                        // while tearing down the foreground service cleanly.
                        _isWifiServerRunning.value = false
                        stopForegroundAndSelfOnly()
                    }
                    WifiTransferServerStatus.STOPPED -> {
                        _isWifiServerRunning.value = false
                        stopForegroundAndSelfOnly()
                    }
                }
            }
        }
    }

    private fun stopServerAndForeground() {
        observerScope?.cancel()
        observerScope = null
        WifiTransferServer.getSharedInstance(applicationContext).stop(clearSessionHistory = true)
        _isWifiServerRunning.value = false
        stopForegroundAndSelfOnly()
    }

    private fun stopForegroundAndSelfOnly() {
        observerScope?.cancel()
        observerScope = null
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        runCatching {
            NotificationManagerCompat.from(applicationContext).cancel(NOTIFICATION_ID)
        }
        stopSelf()
    }

    override fun onDestroy() {
        observerScope?.cancel()
        observerScope = null
        val server = WifiTransferServer.getSharedInstance(applicationContext)
        val status = server.uiState.value.status
        if (status == WifiTransferServerStatus.ACTIVE || status == WifiTransferServerStatus.STARTING) {
            server.stop(clearSessionHistory = true)
        }
        _isWifiServerRunning.value = false
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            "Aura Share Transfer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps Aura Share local Wi-Fi transfers active in the background."
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun updateNotification(contentText: String) {
        runCatching {
            NotificationManagerCompat.from(applicationContext)
                .notify(NOTIFICATION_ID, buildOngoingNotification(contentText))
        }
    }

    private fun buildOngoingNotification(contentText: String): Notification {
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)

        val openAppIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_AURA_SHARE, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            applicationContext,
            REQUEST_CODE_OPEN_APP,
            openAppIntent,
            pendingFlags
        )

        val stopIntent = Intent(applicationContext, AuraShareService::class.java).apply {
            action = ACTION_STOP_AURA_SHARE
        }
        val stopPendingIntent = PendingIntent.getService(
            applicationContext,
            REQUEST_CODE_STOP_ACTION,
            stopIntent,
            pendingFlags
        )

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Aura Share Active")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop",
                stopPendingIntent
            )
            .build()
    }

    companion object {
        const val ACTION_START_AURA_SHARE = "com.istiak.auraplayer.action.START_AURA_SHARE"
        const val ACTION_STOP_AURA_SHARE = "com.istiak.auraplayer.action.STOP_AURA_SHARE"
        const val EXTRA_OPEN_AURA_SHARE = "extra_open_aura_share"
        private const val EXTRA_FORCE_RESTART = "extra_force_restart"

        private const val NOTIFICATION_CHANNEL_ID = "aura_share_transfer_channel"
        private const val NOTIFICATION_ID = 4207
        private const val REQUEST_CODE_OPEN_APP = 4208
        private const val REQUEST_CODE_STOP_ACTION = 4209

        private val _isWifiServerRunning = MutableStateFlow(false)
        val isWifiServerRunning: StateFlow<Boolean> = _isWifiServerRunning.asStateFlow()

        fun startService(context: Context, forceRestart: Boolean = false) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, AuraShareService::class.java).apply {
                action = ACTION_START_AURA_SHARE
                putExtra(EXTRA_FORCE_RESTART, forceRestart)
            }
            runCatching {
                ContextCompat.startForegroundService(appCtx, intent)
            }
        }

        fun stopService(context: Context) {
            val appCtx = context.applicationContext
            WifiTransferServer.getSharedInstance(appCtx).stop(clearSessionHistory = true)
            _isWifiServerRunning.value = false
            val stopIntent = Intent(appCtx, AuraShareService::class.java).apply {
                action = ACTION_STOP_AURA_SHARE
            }
            runCatching {
                appCtx.stopService(stopIntent)
            }
            runCatching {
                NotificationManagerCompat.from(appCtx).cancel(NOTIFICATION_ID)
            }
        }
    }
}
