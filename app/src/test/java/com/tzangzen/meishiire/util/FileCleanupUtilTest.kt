package com.tzangzen.meishiire.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileCleanupUtilTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun deleteOlderThan_nonExistentDir_returnsZero() {
        val nonExistent = File(tempFolder.root, "does_not_exist")
        val deleted = FileCleanupUtil.deleteOlderThan(nonExistent, 1000L, 2000L)
        assertEquals(0, deleted)
    }

    @Test
    fun deleteOlderThan_ignoresSubdirectories() {
        val baseDir = tempFolder.newFolder("backups")
        val subDir = File(baseDir, "nested_dir").apply { mkdirs(); setLastModified(100L) }
        val deleted = FileCleanupUtil.deleteOlderThan(baseDir, 1000L, 5000L)
        assertEquals(0, deleted)
        assertTrue(subDir.exists())
    }

    @Test
    fun deleteOlderThan_deletesOldFilesOnly() {
        val baseDir = tempFolder.newFolder("backups")
        val oldFile = File(baseDir, "old.zip").apply { writeText("old"); setLastModified(1000L) }
        val newFile = File(baseDir, "new.zip").apply { writeText("new"); setLastModified(9500L) }

        val deleted = FileCleanupUtil.deleteOlderThan(baseDir, 5000L, 10000L)
        assertEquals(1, deleted)
        assertFalse(oldFile.exists())
        assertTrue(newFile.exists())
    }

    @Test
    fun deleteOlderThan_exactCutoffBoundary_keepsFile() {
        val baseDir = tempFolder.newFolder("backups")
        val boundaryFile = File(baseDir, "boundary.zip").apply { writeText("b"); setLastModified(5000L) }

        val deleted = FileCleanupUtil.deleteOlderThan(baseDir, 5000L, 10000L)
        assertEquals(0, deleted)
        assertTrue(boundaryFile.exists())
    }
}
