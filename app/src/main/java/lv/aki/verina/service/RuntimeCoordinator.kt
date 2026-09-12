package lv.aki.verina.service

import lv.aki.verina.web.service.WebControlStatus

interface EventMonitorController {
    val running: Boolean
    fun start()
    fun stop()
}

interface WebControlController {
    val running: Boolean
    suspend fun start(): Int
    fun stop()
}

data class RuntimeSnapshot(
    val eventEnabled: Boolean,
    val webStatus: WebControlStatus
)

class RuntimeCoordinator(
    private val eventMonitor: EventMonitorController,
    private val webControl: WebControlController
) {
    suspend fun reconcile(eventEnabled: Boolean, webEnabled: Boolean): RuntimeSnapshot {
        if (eventEnabled) eventMonitor.start() else eventMonitor.stop()

        val webStatus = if (webEnabled) {
            try {
                WebControlStatus.Running(webControl.start())
            } catch (error: Exception) {
                WebControlStatus.Error(error.message ?: "未知错误")
            }
        } else {
            webControl.stop()
            WebControlStatus.Stopped
        }

        return RuntimeSnapshot(eventEnabled = eventMonitor.running, webStatus = webStatus)
    }

    fun stopAll() {
        eventMonitor.stop()
        webControl.stop()
    }
}

object RuntimeNotificationText {
    fun build(eventEnabled: Boolean, webStatus: WebControlStatus): String = when {
        eventEnabled && webStatus is WebControlStatus.Running ->
            "事件监听与 Web 控制已启用 · 端口 ${webStatus.port}"
        eventEnabled && webStatus is WebControlStatus.Error ->
            "事件监听已启用 · Web 控制启动失败：${webStatus.message}"
        eventEnabled -> "事件监听已启用"
        webStatus is WebControlStatus.Running -> "Web 控制已启用 · 端口 ${webStatus.port}"
        webStatus is WebControlStatus.Error -> "Web 控制启动失败：${webStatus.message}"
        webStatus is WebControlStatus.Starting -> "Web 控制正在启动"
        else -> "Verina 正在运行"
    }
}
