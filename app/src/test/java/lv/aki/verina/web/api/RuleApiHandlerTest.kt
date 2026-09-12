package lv.aki.verina.web.api

import kotlinx.coroutines.runBlocking
import lv.aki.verina.web.http.HttpRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Assert.assertThrows

class RuleApiHandlerTest {
    private val codec = RuleJsonCodec()
    private val initialRule = validRule().copy(id = 4, createdAt = 100)
    private val store = FakeRuleStore(mutableListOf(initialRule))
    private val handler = RuleApiHandler(store, codec, RuleValidator())

    @Test
    fun `lists and reads rules`() = runBlocking {
        val list = handler.handle(request("GET", "/api/rules"))
        val detail = handler.handle(request("GET", "/api/rules/4"))

        assertEquals(200, list.status)
        assertTrue(list.body.text().contains("Forward messages"))
        assertEquals(200, detail.status)
        assertTrue(detail.body.text().contains("\"id\":4"))
    }

    @Test
    fun `creates a validated rule`() = runBlocking {
        val response = handler.handle(request("POST", "/api/rules", codec.encode(validRule())))

        assertEquals(201, response.status)
        assertEquals(2, store.rules.size)
        assertTrue(response.body.text().contains("\"id\":5"))
    }

    @Test
    fun `updates exactly one rule`() = runBlocking {
        val changed = initialRule.copy(name = "Updated")
        val response = handler.handle(request("PUT", "/api/rules/4", codec.encode(changed)))

        assertEquals(200, response.status)
        assertEquals("Updated", store.rules.single().name)
        assertEquals(100, store.rules.single().createdAt)
    }

    @Test
    fun `toggles and deletes a rule`() = runBlocking {
        val toggled = handler.handle(request("PATCH", "/api/rules/4/enabled", "{\"enabled\":false}"))
        val deleted = handler.handle(request("DELETE", "/api/rules/4"))

        assertEquals(200, toggled.status)
        assertTrue(toggled.body.text().contains("\"enabled\":false"))
        assertEquals(204, deleted.status)
        assertTrue(store.rules.isEmpty())
    }

    @Test
    fun `returns field errors for invalid input`() = runBlocking {
        val response = handler.handle(request("POST", "/api/rules", codec.encode(validRule().copy(name = ""))))

        assertEquals(400, response.status)
        assertTrue(response.body.text().contains("\"fields\""))
        assertTrue(response.body.text().contains("\"name\""))
    }

    @Test
    fun `returns not found and method not allowed`() = runBlocking {
        assertEquals(404, handler.handle(request("GET", "/api/rules/999")).status)
        assertEquals(405, handler.handle(request("PATCH", "/api/rules/4")).status)
        assertEquals(404, handler.handle(request("GET", "/api/nope")).status)
    }

    @Test
    fun `returns bad request for malformed json`() = runBlocking {
        assertEquals(400, handler.handle(request("POST", "/api/rules", "not json")).status)
        assertEquals(
            400,
            handler.handle(request("POST", "/api/rules", """{"name":null}""")).status
        )
    }

    @Test
    fun `requires json for mutations`() = runBlocking {
        val response = handler.handle(
            request(
                method = "POST",
                path = "/api/rules",
                body = codec.encode(validRule()),
                headers = trustedHeaders(contentType = "text/plain")
            )
        )

        assertEquals(415, response.status)
    }

    @Test
    fun `rejects untrusted host and cross origin requests`() = runBlocking {
        val untrustedHost = handler.handle(
            request("GET", "/api/rules", headers = mapOf("host" to "attacker.example"))
        )
        val crossOrigin = handler.handle(
            request(
                "POST",
                "/api/rules",
                codec.encode(validRule()),
                trustedHeaders(origin = "http://attacker.example")
            )
        )

        assertEquals(403, untrustedHost.status)
        assertEquals(403, crossOrigin.status)
    }

    @Test
    fun `accepts numeric addresses outside private ipv4 ranges`() = runBlocking {
        val response = handler.handle(
            request("GET", "/api/rules", headers = mapOf("host" to "100.64.0.7:3189"))
        )

        assertEquals(200, response.status)
    }

    @Test
    fun `test runs an unsaved rule without persisting it`() = runBlocking {
        val draft = validRule().copy(
            name = "Unsaved draft",
            actions = listOf(
                validRule().actions.single().copy(url = "http://127.0.0.1:1")
            )
        )
        val body = """{"rule":${codec.encode(draft)},"variables":{"sender":"10086"}}"""

        val response = handler.handle(request("POST", "/api/testrun", body))

        assertEquals(200, response.status)
        assertTrue(response.body.text().contains("\"actionIndex\":0"))
        assertEquals(listOf(initialRule), store.rules)
    }

    @Test
    fun `test run rejects non-string variables`() = runBlocking {
        val body = """{"rule":${codec.encode(validRule())},"variables":{"sender":10086}}"""

        val response = handler.handle(request("POST", "/api/testrun", body))

        assertEquals(400, response.status)
        assertTrue(response.body.text().contains("variables.sender"))
    }

    @Test
    fun `requires enabled field in patch`() = runBlocking {
        val response = handler.handle(request("PATCH", "/api/rules/4/enabled", "{}"))

        assertEquals(400, response.status)
        assertTrue(response.body.text().contains("\"enabled\""))
        assertTrue(store.rules.single().enabled)
    }

    @Test
    fun `does not disguise store failures as malformed json`() {
        val failingHandler = RuleApiHandler(object : RuleStore {
            override suspend fun list(): List<RuleDto> = error("database unavailable")
            override suspend fun get(id: Long): RuleDto? = null
            override suspend fun create(rule: RuleDto): RuleDto = rule
            override suspend fun update(id: Long, rule: RuleDto): RuleDto? = null
            override suspend fun setEnabled(id: Long, enabled: Boolean): RuleDto? = null
            override suspend fun delete(id: Long): Boolean = false
        })

        assertThrows(IllegalStateException::class.java) {
            runBlocking { failingHandler.handle(request("GET", "/api/rules")) }
        }
    }

    private fun request(
        method: String,
        path: String,
        body: String = "",
        headers: Map<String, String> = trustedHeaders(
            contentType = if (method in setOf("POST", "PUT", "PATCH")) "application/json" else null
        )
    ) = HttpRequest(
        method = method,
        path = path,
        headers = headers,
        body = body.toByteArray()
    )

    private fun trustedHeaders(
        contentType: String? = "application/json",
        origin: String? = null
    ): Map<String, String> = buildMap {
        put("host", "192.168.1.8:3189")
        contentType?.let { put("content-type", it) }
        origin?.let { put("origin", it) }
    }

    private fun validRule() = RuleDto(
        name = "Forward messages",
        eventType = "SMS_RECEIVED",
        enabled = true,
        eventConfig = "{}",
        actions = listOf(ActionDto(method = "POST", url = "https://example.test", headers = "{}"))
    )

    private class FakeRuleStore(val rules: MutableList<RuleDto>) : RuleStore {
        override suspend fun list(): List<RuleDto> = rules.toList()
        override suspend fun get(id: Long): RuleDto? = rules.find { it.id == id }

        override suspend fun create(rule: RuleDto): RuleDto {
            val created = rule.copy(id = (rules.maxOfOrNull { it.id } ?: 0) + 1, createdAt = 200)
            rules += created
            return created
        }

        override suspend fun update(id: Long, rule: RuleDto): RuleDto? {
            val index = rules.indexOfFirst { it.id == id }
            if (index < 0) return null
            val updated = rule.copy(id = id, createdAt = rules[index].createdAt)
            rules[index] = updated
            return updated
        }

        override suspend fun setEnabled(id: Long, enabled: Boolean): RuleDto? {
            val rule = get(id) ?: return null
            val updated = rule.copy(enabled = enabled)
            rules[rules.indexOf(rule)] = updated
            return updated
        }

        override suspend fun delete(id: Long): Boolean = rules.removeIf { it.id == id }
    }

    private fun ByteArray.text() = toString(Charsets.UTF_8)
}
