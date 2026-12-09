package com.tzangzen.meishiire

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class LocalSystemInstructionTest {

    @Test
    fun `local system instruction splits department and title like dept_b`() {
        val local = AiDirectImageParser.LOCAL_SYSTEM_INSTRUCTION_ZH
        val shared = AiDirectImageParser.SYSTEM_INSTRUCTION_ZH
        assertNotEquals(shared, local)
        assertTrue(local.contains("大阪支社 法人営業部 第二課"))
        assertTrue(shared.contains("- 部门与头衔："))
        assertFalse(local.contains("- 部门与头衔："))
        assertEquals(3221, local.length)
        val file = listOf(File("src/debug/assets/dept_b.txt"), File("app/src/debug/assets/dept_b.txt")).firstOrNull { it.exists() }
        assertNotNull(file)
        assertEquals(file!!.readText(Charsets.UTF_8), local)
    }
}
