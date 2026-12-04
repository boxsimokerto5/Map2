package com.example.location

import android.Manifest
import android.app.ForegroundServiceStartNotAllowedException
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
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

enum class NavigationServiceAction {
    STOP_NAVIGATION,
    TOGGLE_VOICE
}

object NavigationServiceEvents {
    private val _actions = MutableSharedFlow<NavigationServiceAction>(extraBufferCapacity = 8)
    val actions: SharedFlow<NavigationServiceAction> = _actions.asSharedFlow()

    internal fun emit(action: NavigationServiceAction) {
        _actions.tryEmit(action)
    }
}

class NavigationForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_NAVIGATION -> {
                NavigationServiceEvents.emit(NavigationServiceAction.STOP_NAVIGATION)
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_VOICE -> {
                NavigationServiceEvents.emit(NavigationServiceAction.TOGGLE_VOICE)
                return START_NOT_STICKY
            }
        }

        if (!hasLocationPermission(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Navigasi VeloWay Aktif" }
        val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE).orEmpty().ifBlank { "Pelacakan GPS & panduan suara berjalan" }
        val destination = intent?.getStringExtra(EXTRA_DESTINATION).orEmpty()
        val voiceEnabled = intent?.getBooleanExtra(EXTRA_VOICE_ENABLED, true) ?: true

        val notification = buildNotification(
            title = title,
            subtitle = subtitle,
            destination = destination,
            voiceEnabled = voiceEnabled
        )

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        } else {
            0
        }

        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        } catch (e: SecurityException) {
            stopSelf()
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                e is ForegroundServiceStartNotAllowedException
            ) {
                stopSelf()
            } else {
                stopSelf()
            }
        }

        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        NavigationServiceEvents.emit(NavigationServiceAction.STOP_NAVIGATION)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Navigasi Aktif",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Menampilkan arahan belokan dan menjaga GPS tetap aktif saat layar terkunci"
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(
        title: String,
        subtitle: String,
        destination: String,
        voiceEnabled: Boolean
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleVoiceIntent = Intent(this, NavigationForegroundService::class.java).apply {
            action = ACTION_TOGGLE_VOICE
        }
        val toggleVoicePendingIntent = PendingIntent.getService(
            this,
            REQ_TOGGLE_VOICE,
            toggleVoiceIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, NavigationForegroundService::class.java).apply {
            action = ACTION_STOP_NAVIGATION
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            REQ_STOP_NAV,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_nav_notification)
            .setContentTitle(title)
            .setContentText(subtitle)
            .apply {
                if (destination.isNotBlank()) {
                    setSubText(destination)
                }
            }
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPendingIntent)
            .addAction(
                0,
                if (voiceEnabled) "Bisukan Suara" else "Aktifkan Suara",
                toggleVoicePendingIntent
            )
            .addAction(
                0,
                "Akhiri",
                stopPendingIntent
            )
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "veloway_nav_channel"
        private const val NOTIFICATION_ID = 4102
        private const val REQ_OPEN_APP = 100
        private const val REQ_TOGGLE_VOICE = 101
        private const val REQ_STOP_NAV = 102

        private const val ACTION_START_OR_UPDATE = "${BuildConfig.APPLICATION_ID}.action.NAV_START_OR_UPDATE"
        private const val ACTION_STOP_NAVIGATION = "${BuildConfig.APPLICATION_ID}.action.NAV_STOP"
        private const val ACTION_TOGGLE_VOICE = "${BuildConfig.APPLICATION_ID}.action.NAV_TOGGLE_VOICE"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_DESTINATION = "extra_destination"
        private const val EXTRA_VOICE_ENABLED = "extra_voice_enabled"

        fun hasLocationPermission(context: Context): Boolean {
            val fine = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            return fine || coarse
        }

        fun startOrUpdate(
            context: Context,
            title: String,
            subtitle: String,
            destination: String,
            voiceEnabled: Boolean
        ) {
            if (!hasLocationPermission(context)) return
            val intent = Intent(context, NavigationForegroundService::class.java).apply {
                action = ACTION_START_OR_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_DESTINATION, destination)
                putExtra(EXTRA_VOICE_ENABLED, voiceEnabled)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, NavigationForegroundService::class.java))
            }
        }
    }
}
