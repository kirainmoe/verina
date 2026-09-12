package lv.aki.verina.web.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.io.IOException
import java.util.concurrent.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import lv.aki.verina.R
import lv.aki.verina.data.db.AppDatabase
import lv.aki.verina.data.repository.RuleRepository
import lv.aki.verina.web.api.RepositoryRuleStore
import lv.aki.verina.web.api.RuleApiHandler
import lv.aki.verina.web.api.WebRequestRouter
import lv.aki.verina.web.http.AssetSource
import lv.aki.verina.web.http.StaticAssetHandler
import lv.aki.verina.web.http.WebControlServer

class WebControlService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var preferences: WebControlPreferences
    private var server: WebControlServer? = null
    private var startJob: Job? = null
    private val serverLock = Any()
    @Volatile
    private var destroyed = false

    override fun onCreate() {
        super.onCreate()
        synchronized(serverLock) { destroyed = false }
        preferences = WebControlPreferences(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        synchronized(serverLock) {
            if (server?.isRunning == true || startJob?.isActive == true) return START_STICKY
        }
        startForeground(NOTIFICATION_ID, buildNotification("正在启动…"))

        WebControlStatusStore.update(WebControlStatus.Starting)
        startJob = scope.launch {
            if (!preferences.enabled.first()) {
                stopSelf()
                return@launch
            }
            var newServer: WebControlServer? = null
            try {
                val candidate = createServer()
                newServer = candidate
                synchronized(serverLock) {
                    if (destroyed) throw CancellationException("Service was destroyed")
                    server = candidate
                }
                val port = candidate.start()
                synchronized(serverLock) {
                    if (destroyed || server !== candidate) {
                        throw CancellationException("Service was destroyed")
                    }
                    WebControlStatusStore.update(WebControlStatus.Running(port))
                    updateNotification("正在监听端口 $port")
                }
                Log.i(TAG, "Web control panel listening on 0.0.0.0:$port")
            } catch (error: CancellationException) {
                newServer?.let(::releaseServer)
                throw error
            } catch (error: Exception) {
                newServer?.let(::releaseServer)
                if (destroyed) return@launch
                val message = error.message ?: "无法启动 Web 控制面板"
                Log.e(TAG, "Unable to start Web control panel", error)
                WebControlStatusStore.update(WebControlStatus.Error(message))
                updateNotification("启动失败：$message")
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        startJob?.cancel()
        val ownedServer = synchronized(serverLock) {
            destroyed = true
            server.also { server = null }
        }
        ownedServer?.stop()
        scope.cancel()
        WebControlStatusStore.update(WebControlStatus.Stopped)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    private fun releaseServer(candidate: WebControlServer) {
        synchronized(serverLock) {
            if (server === candidate) server = null
        }
        candidate.stop()
    }

    private fun createServer(): WebControlServer {
        val repository = RuleRepository(AppDatabase.getInstance(applicationContext))
        val api = RuleApiHandler(RepositoryRuleStore(repository))
        val source = AssetSource { path ->
            try {
                assets.open("web/$path").use { it.readBytes() }
            } catch (_: IOException) {
                null
            }
        }
        return WebControlServer(WebRequestRouter(api, StaticAssetHandler(source)))
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Verina Web 控制面板",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "局域网 Web 控制面板运行状态"
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(text))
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
            .setContentTitle("Verina Web 控制面板")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val TAG = "WebControlService"
        private const val CHANNEL_ID = "verina_web_control_channel"
        private const val NOTIFICATION_ID = 2

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, WebControlService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WebControlService::class.java))
        }
    }
}
