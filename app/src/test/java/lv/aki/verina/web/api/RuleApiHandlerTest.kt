package lv.aki.verina.web.api

import kotlinx.coroutines.runBlocking
import lv.aki.verina.web.http.HttpRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
    }

    private fun request(method: String, path: String, body: String = "") = HttpRequest(
        method = method,
        path = path,
        headers = emptyMap(),
        body = body.toByteArray()
    )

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
