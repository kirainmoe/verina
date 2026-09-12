package lv.aki.verina.service

import kotlinx.coroutines.runBlocking
import lv.aki.verina.web.service.WebControlStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeCoordinatorTest {
    @Test
    fun `reconciles two independent modules idempotently`() = runBlocking {
        val events = FakeEventMonitor()
        val web = FakeWebControl()
        val coordinator = RuntimeCoordinator(events, web)

        coordinator.reconcile(eventEnabled = true, webEnabled = true)
        coordinator.reconcile(eventEnabled = true, webEnabled = true)
        coordinator.reconcile(eventEnabled = false, webEnabled = true)
        coordinator.reconcile(eventEnabled = false, webEnabled = false)

        assertEquals(1, events.starts)
        assertEquals(1, events.stops)
        assertEquals(1, web.starts)
        assertEquals(1, web.stops)
    }

    @Test
    fun `keeps event monitor running when web startup fails`() = runBlocking {
        val events = FakeEventMonitor()
        val web = FakeWebControl(failure = IllegalStateException("port unavailable"))
        val coordinator = RuntimeCoordinator(events, web)

        val snapshot = coordinator.reconcile(eventEnabled = true, webEnabled = true)

        assertTrue(events.running)
        assertTrue(snapshot.webStatus is WebControlStatus.Error)
    }

    @Test
    fun `builds one notification text for every enabled combination`() {
        assertEquals(
            "事件监听已启用",
            RuntimeNotificationText.build(true, WebControlStatus.Stopped)
        )
        assertEquals(
            "Web 控制已启用 · 端口 3189",
            RuntimeNotificationText.build(false, WebControlStatus.Running(3189))
        )
        assertEquals(
            "事件监听与 Web 控制已启用 · 端口 3189",
            RuntimeNotificationText.build(true, WebControlStatus.Running(3189))
        )
        assertEquals(
            "Web 控制启动失败：port unavailable",
            RuntimeNotificationText.build(false, WebControlStatus.Error("port unavailable"))
        )
    }

    private class FakeEventMonitor : EventMonitorController {
        override var running = false
        var starts = 0
        var stops = 0

        override fun start() {
            if (running) return
            running = true
            starts++
        }

        override fun stop() {
            if (!running) return
            running = false
            stops++
        }
    }

    private class FakeWebControl(
        private val failure: Exception? = null
    ) : WebControlController {
        override var running = false
        var starts = 0
        var stops = 0

        override suspend fun start(): Int {
            if (running) return 3189
            failure?.let { throw it }
            running = true
            starts++
            return 3189
        }

        override fun stop() {
            if (!running) return
            running = false
            stops++
        }
    }
}
