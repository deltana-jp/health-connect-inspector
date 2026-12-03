package jp.co.deltana.hcinspector.export

import org.junit.Assert.assertEquals
import org.junit.Test

class JsonTest {

    @Test
    fun `JSON escapes special characters and preserves other Unicode characters`() {
        val input = "q\"b\\s/\n\r\t\b\u000C\u0001\u2028\u2029é日本"
        assertEquals(
            "\"q\\\"b\\\\s/\\n\\r\\t\\b\\f\\u0001\\u2028\\u2029é日本\"",
            Json.write(input),
        )
    }

    @Test
    fun `JSON escapes unpaired surrogates and preserves valid pairs`() {
        val input = "ok😀" + '\uD800' + "x" + '\uDC00'
        assertEquals("\"ok😀\\ud800x\\udc00\"", Json.write(input))
    }

    @Test
    fun `pretty JSON uses two space indentation and keeps empty containers on one line`() {
        val value = linkedMapOf(
            "a" to 1,
            "b" to emptyList<Any>(),
            "c" to emptyMap<String, Any>(),
            "d" to listOf(true, null, "x"),
            "e" to linkedMapOf("f" to 1.5),
        )
        val expected = """
            {
              "a": 1,
              "b": [],
              "c": {},
              "d": [
                true,
                null,
                "x"
              ],
              "e": {
                "f": 1.5
              }
            }
        """.trimIndent()
        assertEquals(expected, Json.write(value))
    }

    @Test
    fun `compact JSON omits formatting whitespace`() {
        val value = linkedMapOf("a" to listOf(1, 2), "b" to linkedMapOf("c" to "d"))
        assertEquals("""{"a":[1,2],"b":{"c":"d"}}""", Json.write(value, pretty = false))
    }

    @Test
    fun `JSON writes nonfinite floating point values as strings`() {
        val values = listOf(
            Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY,
            Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY,
        )

        assertEquals(
            """["NaN","Infinity","-Infinity","NaN","Infinity","-Infinity"]""",
            Json.write(values, pretty = false),
        )
    }

    @Test
    fun `JSON writes numbers, booleans, nulls, maps, iterables, and object strings`() {
        val custom = object {
            override fun toString(): String = "custom value"
        }
        val value = linkedMapOf(7 to linkedSetOf(42L, 1.5f, false, null, custom))

        assertEquals(
            """{"7":[42,1.5,false,null,"custom value"]}""",
            Json.write(value, pretty = false),
        )
    }
}
