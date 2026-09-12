package lv.aki.verina.web.http

import java.io.IOException
import java.net.BindException
import java.net.ServerSocket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PortSelectorTest {
    @Test
    fun `default range searches every valid port from 3189 upward`() {
        assertEquals(3189, PortSelector.DEFAULT_START_PORT)
        assertEquals(65535, PortSelector.DEFAULT_END_PORT)
    }

    @Test
    fun `selects the first port after occupied ports`() {
        val attempted = mutableListOf<Int>()
        val selector = PortSelector(startPort = 3189, endPort = 3192) { port ->
            attempted += port
            if (port < 3191) throw BindException("Address already in use")
            ServerSocket()
        }

        selector.select().use { selected ->
            assertEquals(3191, selected.port)
            assertEquals(listOf(3189, 3190, 3191), attempted)
        }
    }

    @Test
    fun `surfaces failures that are not address conflicts`() {
        val selector = PortSelector(startPort = 3189, endPort = 3192) {
            throw IOException("permission denied")
        }

        val error = assertThrows(IOException::class.java) { selector.select() }

        assertEquals("permission denied", error.message)
    }

    @Test
    fun `does not scan past a non-conflict bind failure`() {
        val attempted = mutableListOf<Int>()
        val selector = PortSelector(startPort = 3189, endPort = 3192) { port ->
            attempted += port
            throw BindException("Permission denied")
        }

        val error = assertThrows(BindException::class.java) { selector.select() }

        assertEquals("Permission denied", error.message)
        assertEquals(listOf(3189), attempted)
    }

    @Test
    fun `reports when all candidate ports are occupied`() {
        val selector = PortSelector(startPort = 3189, endPort = 3190) {
            throw BindException("Address already in use")
        }

        val error = assertThrows(PortRangeExhaustedException::class.java) { selector.select() }

        assertEquals(3189, error.startPort)
        assertEquals(3190, error.endPort)
    }

    @Test
    fun `cancels an in-progress port scan`() {
        var continueScan = true
        val selector = PortSelector(startPort = 3189, endPort = 3192) {
            continueScan = false
            throw BindException("Address already in use")
        }

        assertThrows(PortSelectionCancelledException::class.java) {
            selector.select { continueScan }
        }
    }
}
