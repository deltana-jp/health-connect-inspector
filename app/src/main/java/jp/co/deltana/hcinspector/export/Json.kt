package jp.co.deltana.hcinspector.export

/**
 * Minimal dependency-free JSON writer. Handles Map / Iterable / String / Number / Boolean / null;
 * anything else is written as its toString().
 * Written by hand because org.json is only a stub in local JVM tests.
 */
object Json {

    fun write(value: Any?, pretty: Boolean = true): String =
        StringBuilder().also { writeValue(it, value, if (pretty) 0 else -1) }.toString()

    /** A negative [depth] writes without newlines or indentation. */
    private fun writeValue(out: StringBuilder, value: Any?, depth: Int) {
        when (value) {
            null -> out.append("null")
            is String -> writeString(out, value)
            is Boolean -> out.append(value)
            is Double, is Float -> {
                val d = (value as Number).toDouble()
                if (d.isFinite()) out.append(value) else writeString(out, value.toString())
            }
            is Byte, is Short, is Int, is Long -> out.append(value)
            is Map<*, *> -> writeContainer(out, value.entries, '{', '}', depth) { entry, d ->
                writeString(out, entry.key.toString())
                out.append(if (depth >= 0) ": " else ":")
                writeValue(out, entry.value, d)
            }
            is Iterable<*> -> writeContainer(out, value.toList(), '[', ']', depth) { item, d ->
                writeValue(out, item, d)
            }
            else -> writeString(out, value.toString())
        }
    }

    private inline fun <T> writeContainer(
        out: StringBuilder,
        items: Collection<T>,
        open: Char,
        close: Char,
        depth: Int,
        writeItem: (T, Int) -> Unit,
    ) {
        out.append(open)
        if (items.isEmpty()) {
            out.append(close)
            return
        }
        val pretty = depth >= 0
        val childDepth = if (pretty) depth + 1 else -1
        items.forEachIndexed { index, item ->
            if (index > 0) out.append(',')
            if (pretty) out.append('\n').append(INDENT.repeat(childDepth))
            writeItem(item, childDepth)
        }
        if (pretty) out.append('\n').append(INDENT.repeat(depth))
        out.append(close)
    }

    private fun writeString(out: StringBuilder, s: String) {
        out.append('"')
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c == '"' -> out.append("\\\"")
                c == '\\' -> out.append("\\\\")
                c == '\n' -> out.append("\\n")
                c == '\r' -> out.append("\\r")
                c == '\t' -> out.append("\\t")
                c == '\b' -> out.append("\\b")
                c == '\u000C' -> out.append("\\f")
                // Also escape line/paragraph separators so the output stays valid when pasted into JavaScript.
                c == '\u2028' || c == '\u2029' -> appendUnicodeEscape(out, c)
                // Keep valid surrogate pairs as-is; escape lone surrogates as \uXXXX so they are not lost when encoded to UTF-8.
                c.isHighSurrogate() -> {
                    if (i + 1 < s.length && s[i + 1].isLowSurrogate()) {
                        out.append(c).append(s[i + 1])
                        i++
                    } else {
                        appendUnicodeEscape(out, c)
                    }
                }
                c.isLowSurrogate() -> appendUnicodeEscape(out, c)
                c < ' ' -> appendUnicodeEscape(out, c)
                else -> out.append(c)
            }
            i++
        }
        out.append('"')
    }

    private fun appendUnicodeEscape(out: StringBuilder, c: Char) {
        out.append("\\u").append(c.code.toString(16).padStart(4, '0'))
    }

    private const val INDENT = "  "
}
