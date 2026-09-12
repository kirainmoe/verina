package lv.aki.verina.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import lv.aki.verina.R
import lv.aki.verina.data.db.AppDatabase
import lv.aki.verina.data.repository.RuleRepository
import lv.aki.verina.engine.RuleEngine
import lv.aki.verina.web.service.WebControlPreferences
import lv.aki.verina.web.service.WebControlRuntime
import lv.aki.verina.web.service.WebControlStatus
import lv.aki.verina.web.service.WebControlStatusStore

class VerinaForegroundService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var preferences: WebControlPreferences
    private lateinit var coordinator: RuntimeCoordinator
    private var reconcileJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        val repository = RuleRepository(AppDatabase.getInstance(applicationContext))
        coordinator = RuntimeCoordinator(
            EventMonitorRuntime(this, RuleEngine(repository)),
            WebControlRuntime(applicationContext)
        )
        preferences = WebControlPreferences(applicationContext)
        createNotificationChannel()
        Log.i(TAG, "Unified foreground service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification("正在更新运行状态…"))
        reconcileJob?.cancel()
        reconcileJob = scope.launch {
            val (eventEnabled, webEnabled) = combine(
                preferences.eventMonitorEnabled,
                preferences.enabled
            ) { event, web -> event to web }.first()

            if (webEnabled) WebControlStatusStore.update(WebControlStatus.Starting)
            val snapshot = coordinator.reconcile(eventEnabled, webEnabled)
            WebControlStatusStore.update(snapshot.webStatus)

            if (!eventEnabled && !webEnabled) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
            } else {
                updateNotification(RuntimeNotificationText.build(eventEnabled, snapshot.webStatus))
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        reconcileJob?.cancel()
        coordinator.stopAll()
        scope.cancel()
        WebControlStatusStore.update(WebControlStatus.Stopped)
        Log.i(TAG, "Unified foreground service destroyed")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Verina 后台服务",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Verina 事件监听与 Web 控制运行状态"
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Verina")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val TAG = "VerinaForegroundService"
        const val CHANNEL_ID = "verina_foreground_channel"
        const val NOTIFICATION_ID = 1

        fun reconcile(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, VerinaForegroundService::class.java)
            )
        }
    }
}
