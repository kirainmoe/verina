package lv.aki.verina.web.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.google.gson.annotations.SerializedName
import com.google.gson.JsonParseException
import java.lang.reflect.Modifier

class RuleJsonCodecTest {
    private val codec = RuleJsonCodec()

    @Test
    fun `round trips all rule and action fields`() {
        val rule = RuleDto(
            id = 7,
            name = "Forward messages",
            eventType = "SMS_RECEIVED",
            enabled = false,
            createdAt = 1234,
            eventConfig = "{\"sender\":\"10086\"}",
            actions = listOf(
                ActionDto(
                    id = 9,
                    type = "WEBHOOK",
                    method = "POST",
                    url = "https://example.test/hook",
                    headers = "{\"Authorization\":\"secret\"}",
                    body = "{\"message\":\"{{message}}\"}",
                    order = 0,
                    actionConfig = "{}"
                )
            )
        )

        assertEquals(rule, codec.decodeRule(codec.encode(rule)))
    }

    @Test
    fun `preserves a null request body`() {
        val action = ActionDto(url = "https://example.test", body = null)

        val decoded = codec.decodeRule(codec.encode(RuleDto(name = "A", actions = listOf(action))))

        assertNull(decoded.actions.single().body)
    }

    @Test
    fun `pins every api field name against release obfuscation`() {
        listOf(
            RuleDto::class.java,
            ActionDto::class.java,
            EnabledDto::class.java,
            TestRunRequestDto::class.java,
            TestRunActionResultDto::class.java,
            ApiErrorEnvelope::class.java,
            ApiError::class.java
        ).flatMap { type ->
            type.declaredFields.filterNot { it.isSynthetic || Modifier.isStatic(it.modifiers) }
        }.forEach { field ->
            assertNotNull(
                "${field.declaringClass.simpleName}.${field.name} needs @SerializedName",
                field.getAnnotation(SerializedName::class.java)
            )
        }
    }

    @Test
    fun `action order uses the documented orderIndex wire name`() {
        val json = codec.encode(ActionDto(url = "https://example.test", order = 2))

        assertTrue(json.contains("\"orderIndex\":2"))
        assertFalse(json.contains("\"order\":"))
    }

    @Test
    fun `rejects explicit nulls for non-null rule fields`() {
        org.junit.Assert.assertThrows(JsonParseException::class.java) {
            codec.decodeRule("""{"name":null,"actions":[]}""")
        }
        org.junit.Assert.assertThrows(JsonParseException::class.java) {
            codec.decodeRule("""{"name":"A","actions":[null]}""")
        }
    }
}
