package com.wtiaw.looplog.service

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
import android.media.AudioAttributes
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WorkoutRestTimerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var ticker: Job? = null
    private var deadlineMs = 0L
    private var lastStartId = 0
    private var wakeLock: PowerManager.WakeLock? = null
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "组间休息", NotificationManager.IMPORTANCE_LOW),
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        when (intent?.action) {
            ACTION_START -> begin(intent.getIntExtra(EXTRA_SECONDS, 0), intent.getStringExtra(EXTRA_EXERCISE).orEmpty())
            ACTION_ADJUST -> adjust(intent.getIntExtra(EXTRA_SECONDS, 0))
            ACTION_STOP -> end(vibrate = false, reset = true)
            else -> stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        releaseWakeLock()
        if (mutableState.value.isRunning) mutableState.value = RestTimerState()
        super.onDestroy()
    }

    private fun begin(seconds: Int, exerciseName: String) {
        ticker?.cancel()
        val timer = RestTimerState.start(seconds, exerciseName)
        if (!timer.isRunning) {
            end(vibrate = false, reset = true)
            return
        }
        val notification = buildNotification(timer)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: SecurityException) {
            end(vibrate = false, reset = true)
            return
        } catch (_: IllegalStateException) {
            end(vibrate = false, reset = true)
            return
        }
        val durationMs = timer.remainingSec * SECOND_MS
        deadlineMs = SystemClock.elapsedRealtime() + durationMs
        holdWakeLock(durationMs)
        mutableState.value = timer
        ticker = scope.launch {
            while (mutableState.value.isRunning) {
                val remainingMs = deadlineMs - SystemClock.elapsedRealtime()
                if (remainingMs <= 0) {
                    mutableState.value = mutableState.value.countDown(mutableState.value.remainingSec)
                    end(vibrate = true, reset = false)
                    break
                }
                updateCountdown(remainingMs)
                delay((remainingMs - 1) % SECOND_MS + 1)
            }
        }
    }

    private fun updateCountdown(remainingMs: Long) {
        val current = mutableState.value
        val remainingSec = ((remainingMs + SECOND_MS - 1) / SECOND_MS).toInt()
        val updated = current.countDown(current.remainingSec - remainingSec)
        if (current != updated) publish(updated)
    }

    private fun adjust(deltaSec: Int) {
        if (!mutableState.value.isRunning) {
            stopSelf(lastStartId)
            return
        }
        val now = SystemClock.elapsedRealtime()
        val remainingMs = deadlineMs - now
        if (remainingMs > 0) updateCountdown(remainingMs)
        val current = mutableState.value
        val updated = if (remainingMs > 0) current.adjust(deltaSec) else current.countDown(current.remainingSec)
        if (!updated.isRunning) {
            mutableState.value = updated
            end(vibrate = true, reset = false)
        } else {
            deadlineMs += (updated.remainingSec.toLong() - current.remainingSec) * SECOND_MS
            holdWakeLock(deadlineMs - now)
            publish(updated)
        }
    }

    private fun publish(timer: RestTimerState) {
        mutableState.value = timer
        try {
            notifications.notify(NOTIFICATION_ID, buildNotification(timer))
        } catch (_: SecurityException) {
            // The foreground timer continues when notifications are unavailable.
        }
    }

    private fun buildNotification(timer: RestTimerState): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PENDING_FLAGS)
        }
        val time = String.format(Locale.ROOT, "%d:%02d", timer.remainingSec / 60, timer.remainingSec % 60)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(timer.exerciseName.ifBlank { "组间休息" })
            .setContentText(time)
            .setContentIntent(launchIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .addAction(0, "+15s", actionIntent(ACTION_ADJUST, 15))
            .addAction(0, "跳过", actionIntent(ACTION_STOP, 0))
            .build()
    }

    private fun actionIntent(action: String, seconds: Int): PendingIntent =
        PendingIntent.getService(this, 0, serviceIntent(this, action).putExtra(EXTRA_SECONDS, seconds), PENDING_FLAGS)

    private fun end(vibrate: Boolean, reset: Boolean) {
        ticker?.cancel()
        ticker = null
        if (reset) mutableState.value = RestTimerState()
        if (vibrate) vibrateOnCompletion()
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(lastStartId)
    }

    private fun holdWakeLock(remainingMs: Long) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WAKE_LOCK) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        releaseWakeLock()
        val power = getSystemService(PowerManager::class.java) ?: return
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:rest-timer").apply {
            setReferenceCounted(false)
            acquire(remainingMs + SECOND_MS)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    @Suppress("DEPRECATION")
    private fun vibrateOnCompletion() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            getSystemService(Vibrator::class.java)
        }
        try {
            val effect = VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE)
            val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
            vibrator?.vibrate(effect, attributes)
        } catch (_: SecurityException) {
            // A missing vibration permission does not affect timer completion.
        }
    }

    companion object {
        const val CHANNEL_ID = "looplog_rest_timer"
        private const val NOTIFICATION_ID = 3101
        private const val ACTION_START = "com.wtiaw.looplog.action.START_REST_TIMER"
        private const val ACTION_ADJUST = "com.wtiaw.looplog.action.ADJUST_REST_TIMER"
        private const val ACTION_STOP = "com.wtiaw.looplog.action.STOP_REST_TIMER"
        private const val EXTRA_SECONDS = "seconds"
        private const val EXTRA_EXERCISE = "exercise"
        private const val SECOND_MS = 1_000L
        private const val PENDING_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        private val mutableState = MutableStateFlow(RestTimerState())
        val state: StateFlow<RestTimerState> = mutableState.asStateFlow()

        fun startTimer(context: Context, seconds: Int, exerciseName: String) {
            if (seconds <= 0) {
                stopTimer(context)
                return
            }
            val intent = serviceIntent(context, ACTION_START)
                .putExtra(EXTRA_SECONDS, seconds)
                .putExtra(EXTRA_EXERCISE, exerciseName)
            safelyStart { ContextCompat.startForegroundService(context, intent) }
        }

        fun adjustTimer(context: Context, deltaSec: Int) {
            if (state.value.isRunning) {
                val intent = serviceIntent(context, ACTION_ADJUST).putExtra(EXTRA_SECONDS, deltaSec)
                safelyStart { context.startService(intent) }
            }
        }

        fun stopTimer(context: Context) {
            context.stopService(Intent(context, WorkoutRestTimerService::class.java))
        }

        private fun serviceIntent(context: Context, action: String) =
            Intent(context, WorkoutRestTimerService::class.java).setAction(action)

        private inline fun safelyStart(start: () -> Unit) {
            try {
                start()
            } catch (_: SecurityException) {
                // Service access can change between the user's action and dispatch.
            } catch (_: IllegalStateException) {
                // Android can reject service launches when the app is in the background.
            }
        }
    }
}
