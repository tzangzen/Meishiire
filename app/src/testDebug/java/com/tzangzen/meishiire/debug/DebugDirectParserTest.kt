package com.tzangzen.meishiire.debug

import com.tzangzen.meishiire.AiDirectImageParser
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DebugDirectParserTest {

    @Test
    fun `stripJson extracts json and rejects invalid braces`() {
        assertEquals("{\"a\":1}", DebugDirectParser.stripJson("```json\n{\"a\":1}\n```"))
        assertEquals("{\"a\":1}", DebugDirectParser.stripJson("prefix {\"a\":1} suffix"))
        assertNull(DebugDirectParser.stripJson("no braces here"))
        assertNull(DebugDirectParser.stripJson("} before {"))
    }

    @Test
    fun `oneLine normalizes null cr lf and tab`() {
        assertEquals("", DebugDirectParser.oneLine(null))
        assertEquals("a⏎b c", DebugDirectParser.oneLine("a\r\nb\tc"))
    }

    @Test
    fun `resolveSystemText handles default local_zh and unknown`() {
        var calls = 0
        val defaultText = DebugDirectParser.resolveSystemText("default") { calls++; "X" }
        assertNotNull(defaultText)
        assertEquals(AiDirectImageParser.SYSTEM_INSTRUCTION_ZH, defaultText)
        assertEquals(0, calls)

        assertEquals("CUSTOM", DebugDirectParser.resolveSystemText("local_zh") { calls++; "CUSTOM" })
        assertEquals(1, calls)

        assertNull(DebugDirectParser.resolveSystemText("other") { calls++; "X" })
        assertEquals(1, calls)
    }

    @Test
    fun `local_zh asset passes format guard`() {
        val file = listOf(File("src/debug/assets/local_zh.txt"), File("app/src/debug/assets/local_zh.txt")).firstOrNull { it.exists() }
        assertNotNull(file)
        val text = file!!.readText(Charsets.UTF_8)
        assertEquals(3023, text.length)
        assertTrue(text.startsWith("你是名片信息抽取助手"))
        assertTrue(text.contains("nameConfidence"))
        assertFalse(text.contains('$'))
    }

    @Test
    fun `dept_b resolves custom loader and asset passes format guard`() {
        assertEquals("CUSTOM", DebugDirectParser.resolveSystemText("dept_b") { "CUSTOM" })
        val file = listOf(File("src/debug/assets/dept_b.txt"), File("app/src/debug/assets/dept_b.txt")).firstOrNull { it.exists() }
        assertNotNull(file)
        val text = file!!.readText(Charsets.UTF_8)
        assertEquals(3221, text.length)
        assertTrue(text.contains("nameConfidence"))
        assertTrue(text.contains("大阪支社 法人営業部 第二課"))
        assertFalse(text.contains('$'))
    }

    @Test
    fun `dept_c resolves custom loader and asset passes format guard`() {
        assertEquals("CUSTOM", DebugDirectParser.resolveSystemText("dept_c") { "CUSTOM" })
        val file = listOf(File("src/debug/assets/dept_c.txt"), File("app/src/debug/assets/dept_c.txt")).firstOrNull { it.exists() }
        assertNotNull(file)
        val text = file!!.readText(Charsets.UTF_8)
        assertEquals(3433, text.length)
        assertTrue(text.contains("nameConfidence"))
        assertTrue(text.contains("只有图上明确印着直通、Direct、DID 的号码才填直通"))
        assertFalse(text.contains('$'))
    }

    @Test
    fun `dept_d resolves custom loader and asset passes format guard`() {
        assertEquals("CUSTOM", DebugDirectParser.resolveSystemText("dept_d") { "CUSTOM" })
        val file = listOf(File("src/debug/assets/dept_d.txt"), File("app/src/debug/assets/dept_d.txt")).firstOrNull { it.exists() }
        assertNotNull(file)
        val text = file!!.readText(Charsets.UTF_8)
        assertEquals(3286, text.length)
        assertTrue(text.contains("nameConfidence"))
        assertTrue(text.contains("同一个号码只填一个栏位"))
        assertFalse(text.contains('$'))
    }
}
