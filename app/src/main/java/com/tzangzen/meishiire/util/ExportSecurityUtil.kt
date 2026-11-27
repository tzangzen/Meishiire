package com.tzangzen.meishiire.util

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class SecurityCheckResult {
    object ProceedUnencrypted : SecurityCheckResult()
    class ProceedEncrypted(val password: CharArray) : SecurityCheckResult()
    object AbortDueToMissingPassword : SecurityCheckResult()
}

object ExportSecurityUtil {

    fun evaluateExportSecurity(pendingEncrypt: Boolean, pendingPassword: CharArray?): SecurityCheckResult {
        return if (!pendingEncrypt) {
            SecurityCheckResult.ProceedUnencrypted
        } else {
            if (pendingPassword == null || pendingPassword.isEmpty()) {
                SecurityCheckResult.AbortDueToMissingPassword
            } else {
                SecurityCheckResult.ProceedEncrypted(pendingPassword)
            }
        }
    }

    suspend fun safeDeleteDocument(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            DocumentsContract.deleteDocument(context.contentResolver, uri)
        } catch (_: Throwable) {
            false
        }
    }
}
