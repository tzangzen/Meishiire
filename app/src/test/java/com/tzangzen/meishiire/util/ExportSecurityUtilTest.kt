package com.tzangzen.meishiire.util

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportSecurityUtilTest {

    @Test
    fun evaluateExportSecurity_notEncrypt_returnsProceedUnencrypted() {
        val resNull = ExportSecurityUtil.evaluateExportSecurity(false, null)
        assertTrue(resNull is SecurityCheckResult.ProceedUnencrypted)

        val pwd = charArrayOf('a', 'b')
        val resWithPwd = ExportSecurityUtil.evaluateExportSecurity(false, pwd)
        assertTrue(resWithPwd is SecurityCheckResult.ProceedUnencrypted)
    }

    @Test
    fun evaluateExportSecurity_encryptWithNullPassword_returnsAbort() {
        val res = ExportSecurityUtil.evaluateExportSecurity(true, null)
        assertTrue(res is SecurityCheckResult.AbortDueToMissingPassword)
    }

    @Test
    fun evaluateExportSecurity_encryptWithEmptyPassword_returnsAbort() {
        val res = ExportSecurityUtil.evaluateExportSecurity(true, CharArray(0))
        assertTrue(res is SecurityCheckResult.AbortDueToMissingPassword)
    }

    @Test
    fun evaluateExportSecurity_encryptWithValidPassword_returnsProceedEncrypted() {
        val pwd = charArrayOf('p', 'a', 's', 's')
        val res = ExportSecurityUtil.evaluateExportSecurity(true, pwd)
        assertTrue(res is SecurityCheckResult.ProceedEncrypted)
        val encrypted = res as SecurityCheckResult.ProceedEncrypted
        assertArrayEquals(pwd, encrypted.password)
    }
}
