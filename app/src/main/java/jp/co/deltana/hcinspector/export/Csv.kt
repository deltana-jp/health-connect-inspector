package jp.co.deltana.hcinspector.export

/** RFC 4180 CSV writer (CRLF line endings; fields are double-quoted only when needed). */
object Csv {

    fun write(header: List<String>, rows: List<List<String>>): String = buildString {
        appendRow(header)
        rows.forEach { appendRow(it) }
    }

    private fun StringBuilder.appendRow(fields: List<String>) {
        fields.joinTo(this, ",") { escape(it) }
        append("\r\n")
    }

    private val SAFE_SIGNED_LITERAL = Regex("""[+-](\d+(\.\d+)?([eE][+-]?\d+)?|\d{2}:\d{2}(:\d{2})?)""")

    fun escape(field: String): String {
        val cleaned = if ('\u0000' in field) field.replace("\u0000", "") else field
        val safe = neutralizeFormula(cleaned)
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + safe.replace("\"", "\"\"") + "\""
        } else {
            safe
        }
    }

    /**
     * Prevents unintended formula evaluation in spreadsheet apps.
     * Negative numbers (-1.5) and time zone offsets (+09:00) are left untouched so their values stay intact.
     */
    private fun neutralizeFormula(field: String): String {
        val trimmed = field.trimStart(' ', '\t')
        if (trimmed.isEmpty()) return field
        val first = trimmed[0]
        if (first == '=' || first == '@') return "'$field"
        if ((first == '+' || first == '-') && !SAFE_SIGNED_LITERAL.matches(trimmed)) return "'$field"
        return field
    }
}
