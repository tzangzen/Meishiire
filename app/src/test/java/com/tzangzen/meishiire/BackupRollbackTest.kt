package com.tzangzen.meishiire

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BackupRollbackTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun rollbackSuccess_deletesSnapshotAndReturnsNull() = runBlocking {
        val cacheDir = tempFolder.newFolder("cache")
        val rescueDir = tempFolder.newFolder("rescue")
        val snapshot = File(cacheDir, "pre_overwrite_snapshot.zip").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4))
        }
        var receivedFile: File? = null

        val kept = rollbackOrKeepSnapshot(snapshot, rescueDir) { file ->
            receivedFile = file
        }

        assertNull(kept)
        assertSame(snapshot, receivedFile)
        assertFalse(snapshot.exists())
        assertTrue(rescueDir.listFiles()?.isEmpty() == true)
    }

    @Test
    fun rollbackThrowsIllegalState_keepsAndMovesSnapshotToRescueDir() = runBlocking {
        val cacheDir = tempFolder.newFolder("cache")
        val rescueDir = tempFolder.newFolder("rescue")
        val payload = "snapshot-content-123".toByteArray()
        val snapshot = File(cacheDir, "pre_overwrite_snapshot.zip").apply {
            writeBytes(payload)
        }

        val kept = rollbackOrKeepSnapshot(snapshot, rescueDir) {
            throw IllegalStateException("rollback exploded")
        }

        assertNotNull(kept)
        assertTrue(kept!!.exists())
        assertEquals(rescueDir.canonicalFile, kept.parentFile?.canonicalFile)
        assertEquals(snapshot.name, kept.name)
        assertArrayEquals(payload, kept.readBytes())
        assertFalse(snapshot.exists())
    }

    @Test
    fun rollbackFails_replacesExistingSameNameFileInRescueDir() = runBlocking {
        val cacheDir = tempFolder.newFolder("cache")
        val rescueDir = tempFolder.newFolder("rescue")
        val oldRescue = File(rescueDir, "pre_overwrite_snapshot.zip").apply {
            writeBytes("old-rescue-bytes".toByteArray())
        }
        val newPayload = "fresh-snapshot-bytes".toByteArray()
        val snapshot = File(cacheDir, "pre_overwrite_snapshot.zip").apply {
            writeBytes(newPayload)
        }

        val kept = rollbackOrKeepSnapshot(snapshot, rescueDir) {
            throw IllegalStateException("rollback failed")
        }

        assertNotNull(kept)
        assertEquals(oldRescue.canonicalFile, kept!!.canonicalFile)
        assertArrayEquals(newPayload, kept.readBytes())
        assertFalse(snapshot.exists())
    }

    @Test
    fun rollbackFails_createsRescueDirWhenMissing() = runBlocking {
        val cacheDir = tempFolder.newFolder("cache")
        val rescueDir = File(tempFolder.root, "nested/restore_rescue")
        assertFalse(rescueDir.exists())
        val payload = "rescue-payload".toByteArray()
        val snapshot = File(cacheDir, "pre_overwrite_snapshot.zip").apply {
            writeBytes(payload)
        }

        val kept = rollbackOrKeepSnapshot(snapshot, rescueDir) {
            throw IllegalStateException("boom")
        }

        assertTrue(rescueDir.exists())
        assertTrue(rescueDir.isDirectory)
        assertNotNull(kept)
        assertEquals(File(rescueDir, snapshot.name).canonicalFile, kept!!.canonicalFile)
        assertArrayEquals(payload, kept.readBytes())
        assertFalse(snapshot.exists())
    }

    @Test
    fun rollbackThrowsCancellationException_keepsSnapshotWithoutRethrowing() = runBlocking {
        val cacheDir = tempFolder.newFolder("cache")
        val rescueDir = tempFolder.newFolder("rescue")
        val payload = "cancelled-snapshot".toByteArray()
        val snapshot = File(cacheDir, "pre_overwrite_snapshot.zip").apply {
            writeBytes(payload)
        }

        val kept = rollbackOrKeepSnapshot(snapshot, rescueDir) {
            throw CancellationException("cancelled")
        }

        assertNotNull(kept)
        assertTrue(kept!!.exists())
        assertArrayEquals(payload, kept.readBytes())
        assertFalse(snapshot.exists())
    }

    @Test
    fun restoreRollbackFailedException_preservesMessageCauseAndRescueFile() {
        val cause = IllegalStateException("original restore error")
        val rescueFile = File("/tmp/restore_rescue/pre_overwrite_snapshot.zip")

        val ex = RestoreRollbackFailedException("original restore error", cause, rescueFile)

        assertEquals("original restore error", ex.message)
        assertSame(cause, ex.cause)
        assertSame(rescueFile, ex.rescueFile)
    }
}
