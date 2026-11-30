package com.example.live

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.AyeshaApplication
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground service keeping live audio/video sessions alive with persistent
 * Mute and End Call notification actions.
 */
class CallForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null

    private var activeCamera = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val app = application as AyeshaApplication

        observerJob = serviceScope.launch {
            app.container.liveSessionManager.callState.collectLatest { state ->
                if (state.isInCall) {
                    updateNotification(
                        isMuted = state.isMuted,
                        modeTitle = state.modeTitleBn,
                        statusLabel = state.status.labelBn
                    )
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as AyeshaApplication
        when (intent?.action) {
            ACTION_START_CALL -> {
                activeCamera = intent.getBooleanExtra(EXTRA_USE_CAMERA, false)
                startForegroundWithTypes(
                    buildNotification(
                        isMuted = app.container.liveSessionManager.callState.value.isMuted,
                        modeTitle = app.container.liveSessionManager.callState.value.modeTitleBn,
                        statusLabel = app.container.liveSessionManager.callState.value.status.labelBn
                    )
                )
            }
            ACTION_TOGGLE_MUTE -> {
                app.container.liveSessionManager.toggleMute()
            }
            ACTION_END_CALL -> {
                app.container.liveSessionManager.endCall()
                stopSelfCleanly()
            }
            ACTION_UPDATE_CAMERA -> {
                activeCamera = intent.getBooleanExtra(EXTRA_USE_CAMERA, false)
                startForegroundWithTypes(
                    buildNotification(
                        isMuted = app.container.liveSessionManager.callState.value.isMuted,
                        modeTitle = app.container.liveSessionManager.callState.value.modeTitleBn,
                        statusLabel = app.container.liveSessionManager.callState.value.status.labelBn
                    )
                )
            }
            ACTION_STOP_SERVICE -> {
                stopSelfCleanly()
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundWithTypes(notification: Notification) {
        var types = 0
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        if (activeCamera && ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && types != 0) {
            startForeground(NOTIFICATION_ID, notification, types)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(isMuted: Boolean, modeTitle: String, statusLabel: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(isMuted, modeTitle, statusLabel))
    }

    private fun buildNotification(
        isMuted: Boolean,
        modeTitle: String,
        statusLabel: String
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val muteIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, CallForegroundService::class.java).setAction(ACTION_TOGGLE_MUTE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val endIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, CallForegroundService::class.java).setAction(ACTION_END_CALL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("আয়শা • $modeTitle")
            .setContentText(statusLabel)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(
                0,
                if (isMuted) "আনমিউট" else "মিউট",
                muteIntent
            )
            .addAction(0, "শেষ করুন", endIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.call_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "আয়শা লাইভ অডিও ও ভিডিওর চলমান বিজ্ঞপ্তি"
        }
        nm.createNotificationChannel(channel)
    }

    private fun stopSelfCleanly() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "ayesha_live_call_channel"
        const val NOTIFICATION_ID = 4001

        const val ACTION_START_CALL = "com.example.live.START_CALL"
        const val ACTION_TOGGLE_MUTE = "com.example.live.TOGGLE_MUTE"
        const val ACTION_END_CALL = "com.example.live.END_CALL"
        const val ACTION_UPDATE_CAMERA = "com.example.live.UPDATE_CAMERA"
        const val ACTION_STOP_SERVICE = "com.example.live.STOP_SERVICE"

        const val EXTRA_USE_CAMERA = "use_camera"
    }
}
