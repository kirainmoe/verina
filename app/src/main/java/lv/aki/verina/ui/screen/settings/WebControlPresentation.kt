package lv.aki.verina.ui.screen.settings

import java.net.Inet4Address
import lv.aki.verina.web.service.NetworkAddressProvider
import lv.aki.verina.web.service.WebControlStatus

data class WebControlPresentation(
    val statusText: String,
    val url: String? = null,
    val detail: String? = null,
    val isError: Boolean = false
)

fun presentWebControl(
    enabled: Boolean,
    status: WebControlStatus,
    address: Inet4Address?
): WebControlPresentation {
    if (!enabled) return WebControlPresentation(statusText = "已关闭")
    return when (status) {
        WebControlStatus.Stopped -> WebControlPresentation(statusText = "等待启动…")
        WebControlStatus.Starting -> WebControlPresentation(statusText = "正在启动…")
        is WebControlStatus.Error -> WebControlPresentation(
            statusText = "启动失败",
            detail = status.message,
            isError = true
        )
        is WebControlStatus.Running -> if (address == null) {
            WebControlPresentation(
                statusText = "等待局域网地址",
                detail = "服务已监听端口 ${status.port}"
            )
        } else {
            WebControlPresentation(
                statusText = "运行中",
                url = NetworkAddressProvider.formatUrl(address, status.port),
                detail = if (status.port == 3189) null
                else "端口 3189 被占用，已使用 ${status.port}"
            )
        }
    }
}
