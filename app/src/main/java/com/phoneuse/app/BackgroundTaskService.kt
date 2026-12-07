package com.phoneuse.app

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import com.phoneuse.notify.Notifier
import com.phoneuse.notify.Taps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Keeps a user-started, no-screen model/data request alive when the activity is minimized.
 * This service does not run tools, observe the screen, or restart tasks after process death.
 * The runner remains the sole executor; its task identity owns this service's lifetime.
 */
internal class BackgroundTaskService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watcher: Job? = null
    private var taskId: String? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getStringExtra(EXTRA_TASK)
        if (intent?.action == STOP) {
            if (id != null && taskId == id && AppGraph.runner.taskQueue.activeTask.value?.id == id) {
                AppGraph.runner.stop()
            }
            if (taskId == null) stopSelf(startId)
            return START_NOT_STICKY
        }
        // Promote immediately, even if the request finished before Android delivered the start.
        if (id == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        val active = AppGraph.runner.taskQueue.activeTask.value
        val stop = PendingIntent.getService(
            this, 0, Intent(this, BackgroundTaskService::class.java).setAction(STOP)
                .setData(android.net.Uri.parse("phoneuse://background/stop/$id"))
                .putExtra(EXTRA_TASK, id),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notifier.builder(this, Notifier.Channel.PROGRESS)
            .setContentTitle("JULI · Background task")
            .setContentText("Processing your request without controlling the screen")
            .setContentIntent(Notifier.open(this, Taps.needsOk(active?.conversationId)))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .addAction(Notification.Action.Builder(null as Icon?, "Stop", stop).build())
            .build()
        try {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Foreground service not available", e)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (active?.id != id) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        taskId = id
        watcher?.cancel()
        releaseWakeLock()
        // Bounded CPU hold for screen-off network processing, never a screen wake-up.
        try {
            val pm = getSystemService(PowerManager::class.java)
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PhoneUse:BackgroundTask")?.apply {
                setReferenceCounted(false)
                acquire(WAKE_LIMIT_MS)
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not acquire bounded wake lock", e)
        }
        watcher = scope.launch {
            AppGraph.runner.taskQueue.activeTask.first { it?.id != id }
            // STOP intents also increment startId. This watcher is cancelled for any new task,
            // so it may stop this service even after the latest notification action.
            if (taskId == id) stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        if (taskId != null && AppGraph.runner.taskQueue.activeTask.value?.id == taskId) {
            AppGraph.runner.stop()
        }
        stopSelf()
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        scope.cancel()
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "BackgroundTask"
        private const val EXTRA_TASK = "task_id"
        private const val STOP = "com.phoneuse.background.STOP"
        private const val NOTIFICATION_ID = 32019
        private const val WAKE_LIMIT_MS = 10 * 60 * 1000L

        fun start(context: Context, taskId: String) {
            try {
                context.startForegroundService(Intent(context, BackgroundTaskService::class.java).putExtra(EXTRA_TASK, taskId))
            } catch (e: RuntimeException) {
                // If Android denies the launch, the normal runner still works while the process lives.
                Log.w(TAG, "Could not start foreground data service", e)
            }
        }
    }
}
