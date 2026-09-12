package lv.aki.verina.ui.screen.settings

import java.net.Inet4Address
import java.net.InetAddress
import lv.aki.verina.web.service.WebControlStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebControlPresentationTest {
    @Test
    fun `shows disabled state`() {
        val result = presentWebControl(false, WebControlStatus.Stopped, null)

        assertEquals("已关闭", result.statusText)
        assertNull(result.url)
    }

    @Test
    fun `shows startup state`() {
        assertEquals(
            "正在启动…",
            presentWebControl(true, WebControlStatus.Starting, null).statusText
        )
    }

    @Test
    fun `shows normal and fallback urls`() {
        val address = InetAddress.getByName("192.168.1.8") as Inet4Address
        val normal = presentWebControl(true, WebControlStatus.Running(3189), address)
        val fallback = presentWebControl(true, WebControlStatus.Running(3191), address)

        assertEquals("http://192.168.1.8:3189", normal.url)
        assertNull(normal.detail)
        assertEquals("端口 3189 被占用，已使用 3191", fallback.detail)
    }

    @Test
    fun `explains when network address is not available`() {
        val result = presentWebControl(true, WebControlStatus.Running(3189), null)

        assertEquals("等待局域网地址", result.statusText)
        assertEquals("服务已监听端口 3189", result.detail)
    }

    @Test
    fun `marks startup failures as errors`() {
        val result = presentWebControl(true, WebControlStatus.Error("no ports"), null)

        assertTrue(result.isError)
        assertEquals("启动失败", result.statusText)
        assertEquals("no ports", result.detail)
    }

    @Test
    fun `running state is not an error`() {
        val address = InetAddress.getByName("10.0.0.1") as Inet4Address

        assertFalse(presentWebControl(true, WebControlStatus.Running(3189), address).isError)
    }
}
