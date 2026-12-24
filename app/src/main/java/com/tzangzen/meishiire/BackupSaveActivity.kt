package com.tzangzen.meishiire

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.tzangzen.meishiire.util.ExportSecurityUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

class BackupSaveActivity : ComponentActivity() {

    private var backupFile: File? = null

    private val createDocLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) {
            finish()
            return@registerForActivityResult
        }
        val file = backupFile
        lifecycleScope.launch {
            try {
                if (file == null || !file.isFile) {
                    throw IOException("Backup cache file unavailable")
                }
                withContext(Dispatchers.IO) {
                    val os = contentResolver.openOutputStream(uri)
                        ?: throw IOException("openOutputStream returned null")
                    os.use { out ->
                        file.inputStream().use { it.copyTo(out) }
                    }
                }
                Toast.makeText(
                    this@BackupSaveActivity,
                    R.string.backup_saved_toast,
                    Toast.LENGTH_SHORT
                ).show()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExportSecurityUtil.safeDeleteDocument(this@BackupSaveActivity, uri)
                Toast.makeText(
                    this@BackupSaveActivity,
                    getString(R.string.backup_save_fail_toast, e.message ?: ""),
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val path = intent.getStringExtra(EXTRA_FILE_PATH)
        val fileName = intent.getStringExtra(EXTRA_FILE_NAME)
        val candidate = if (!path.isNullOrBlank() && !fileName.isNullOrBlank()) {
            try {
                val backupsDir = File(cacheDir, "backups").canonicalFile
                val resolved = File(path).canonicalFile
                val isUnderBackupsDir = resolved.path.startsWith(backupsDir.path + File.separator)
                if (isUnderBackupsDir && resolved.isFile) resolved else null
            } catch (_: IOException) {
                null
            }
        } else {
            null
        }

        if (candidate == null || fileName.isNullOrBlank()) {
            Toast.makeText(
                this,
                getString(R.string.backup_save_fail_toast, "Backup cache file unavailable"),
                Toast.LENGTH_LONG
            ).show()
            finish()
            return
        }

        backupFile = candidate
        if (savedInstanceState == null) {
            createDocLauncher.launch(fileName)
        }
    }

    companion object {
        const val EXTRA_FILE_PATH = "extra_file_path"
        const val EXTRA_FILE_NAME = "extra_file_name"
    }
}
