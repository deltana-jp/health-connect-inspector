package jp.co.deltana.hcinspector.export

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvTest {

    @Test
    fun `CSV strips NUL and neutralizes formulas while preserving negative numbers and offsets`() {
        assertEquals("ab", Csv.escape("a\u0000b"))
        assertEquals("'=SUM(A1)", Csv.escape("=SUM(A1)"))
        assertEquals("'@cmd", Csv.escape("@cmd"))
        assertEquals("'+cmd|calc", Csv.escape("+cmd|calc"))
        assertEquals("'-2+3", Csv.escape("-2+3"))
        assertEquals("'  =SUM(A1)", Csv.escape("  =SUM(A1)"))
        assertEquals("'\t@cmd", Csv.escape("\t@cmd"))
        assertEquals("' +cmd|calc", Csv.escape(" +cmd|calc"))
        assertEquals("'\t -2+3", Csv.escape("\t -2+3"))
        assertEquals("'=SUM(A1)", Csv.escape("\u0000=SUM(A1)"))
        assertEquals("-1.5", Csv.escape("-1.5"))
        assertEquals("+09:00", Csv.escape("+09:00"))
        assertEquals("-05:00", Csv.escape("-05:00"))
    }

    @Test
    fun `CSV quotes fields only when required`() {
        assertEquals("plain", Csv.escape("plain"))
        assertEquals("", Csv.escape(""))
        assertEquals("\"a,b\"", Csv.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", Csv.escape("say \"hi\""))
        assertEquals("\"line1\nline2\"", Csv.escape("line1\nline2"))
        assertEquals("\"cr\r\"", Csv.escape("cr\r"))
        assertEquals(" spaced ", Csv.escape(" spaced "))
    }

    @Test
    fun `CSV ends every row with CRLF`() {
        val header = listOf("name", "value")
        val rows = listOf(listOf("first", ""), listOf("second", "a,b"))

        assertEquals("name,value\r\nfirst,\r\nsecond,\"a,b\"\r\n", Csv.write(header, rows))
    }
}
