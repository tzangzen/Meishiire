package com.tzangzen.meishiire

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

data class BackupManifest(
    val backupFormatVersion: Int,
    val dbVersion: Int,
    val createdAt: String,
    val cardCount: Int
)

data class RestoreResult(
    val addedCount: Int,
    val mergedCount: Int,
    val skippedCount: Int,
    val restoredPhotosCount: Int,
    val isAborted: Boolean = false
)

class VersionIncompatibleException(val dbVersion: Int, val backupFormatVersion: Int) : Exception()

class EncryptedBackupPasswordRequiredException : IllegalStateException("Encrypted backup requires password")

class RestoreRollbackFailedException(
    message: String?,
    cause: Throwable?,
    val rescueFile: File?
) : Exception(message, cause)

sealed class RestoreDecision {
    data class DirectInsert(val obj: JSONObject, val card: Meishi) : RestoreDecision()
    data class Merge(val obj: JSONObject, val targetCard: Meishi, val updatedCard: Meishi) : RestoreDecision()
    data class Skip(val obj: JSONObject, val matchedId: Long?) : RestoreDecision()
}

object BackupRestoreManager {

    const val CURRENT_BACKUP_FORMAT_VERSION = 1
    private const val MANIFEST_ENTRY_NAME = "backup_manifest.json"
    private const val DATA_ENTRY_NAME = "meishi_data.json"
    private const val IMAGES_DIR_ENTRY_PREFIX = "images/"

    /**
     * Create a full backup ZIP file
     */
    fun createBackupZip(
        context: Context,
        destZipFile: File,
        targetIds: Set<Long>? = null,
        onProgress: ((stage: Int, current: Int, total: Int) -> Unit)? = null,
        password: CharArray? = null
    ): BackupManifest {
        val dbHelper = MeishiDatabaseHelper(context)
        val rawCards = dbHelper.getAllMeishi()
        val allCards = if (targetIds != null) rawCards.filter { targetIds.contains(it.id) } else rawCards

        val nowStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
        val manifest = BackupManifest(
            backupFormatVersion = CURRENT_BACKUP_FORMAT_VERSION,
            dbVersion = MeishiDatabaseHelper.DATABASE_VERSION,
            createdAt = nowStr,
            cardCount = allCards.size
        )

        // 1. Build manifest JSON
        val manifestJson = JSONObject().apply {
            put("backup_format_version", manifest.backupFormatVersion)
            put("db_version", manifest.dbVersion)
            put("created_at", manifest.createdAt)
            put("card_count", manifest.cardCount)
        }

        // 2. Build data JSON (store image paths as bare filenames)
        val dataArray = JSONArray()
        val photosToZip = mutableSetOf<File>()

        for ((index, card) in allCards.withIndex()) {
            val frontFile = if (card.imagePath.isNotBlank()) File(card.imagePath) else null
            val backFile = if (card.backImagePath.isNotBlank()) File(card.backImagePath) else null

            val frontRelative = if (frontFile != null && frontFile.exists()) {
                photosToZip.add(frontFile)
                frontFile.name
            } else ""

            val backRelative = if (backFile != null && backFile.exists()) {
                photosToZip.add(backFile)
                backFile.name
            } else ""

            val cardObj = meishiToBackupJson(card, frontRelative, backRelative).apply {
                val memos = dbHelper.getMeetingMemosForMeishi(card.id)
                val memosArr = JSONArray()
                memos.forEach { m ->
                    val mObj = JSONObject().apply {
                        put("meetingDate", m.meetingDate)
                        put("location", m.location)
                        put("notes", m.notes)
                        put("followUp", m.followUp)
                        put("createdAt", m.createdAt)
                    }
                    memosArr.put(mObj)
                }
                put("meetingMemos", memosArr)
            }
            dataArray.put(cardObj)
            onProgress?.invoke(1, index + 1, allCards.size)
        }

        val rawRelations = dbHelper.getAllRelations()
        // On batch export, keep only relations whose endpoints are both selected
        val relations = if (targetIds != null) {
            rawRelations.filter { targetIds.contains(it.fromMeishiId) && targetIds.contains(it.toMeishiId) }
        } else {
            rawRelations
        }
        val relsArr = JSONArray()
        relations.forEach { r ->
            val rObj = JSONObject().apply {
                put("fromMeishiId", r.fromMeishiId)
                put("toMeishiId", r.toMeishiId)
                put("relationType", r.relationType)
                put("createdAt", r.createdAt)
            }
            relsArr.put(rObj)
        }

        val rootDataObj = JSONObject().apply {
            put("cards", dataArray)
            put("relations", relsArr)
        }

        val manifestBytes = manifestJson.toString(2).toByteArray(Charsets.UTF_8)
        val dataBytes = rootDataObj.toString(2).toByteArray(Charsets.UTF_8)

        // Shared entry writer: streams entries by name and content
        val writeEntries: (putEntry: (String) -> OutputStream, closeEntry: () -> Unit) -> Unit = { putEntry, closeEntry ->
            putEntry(MANIFEST_ENTRY_NAME).write(manifestBytes)
            closeEntry()

            putEntry(DATA_ENTRY_NAME).write(dataBytes)
            closeEntry()

            val photoTotal = photosToZip.size
            onProgress?.invoke(2, 0, photoTotal)
            for ((index, photo) in photosToZip.withIndex()) {
                val entryOut = putEntry("$IMAGES_DIR_ENTRY_PREFIX${photo.name}")
                FileInputStream(photo).use { fis ->
                    fis.copyTo(entryOut)
                }
                closeEntry()
                onProgress?.invoke(2, index + 1, photoTotal)
            }
        }

        // 3. Write ZIP archive
        if (password == null) {
            java.util.zip.ZipOutputStream(BufferedOutputStream(FileOutputStream(destZipFile))).use { zos ->
                writeEntries(
                    { name ->
                        zos.putNextEntry(java.util.zip.ZipEntry(name))
                        zos
                    },
                    { zos.closeEntry() }
                )
            }
        } else {
            val rawBos = BufferedOutputStream(FileOutputStream(destZipFile))
            try {
                val encZos = com.tzangzen.meishiire.util.ZipEncryptionUtil.createEncryptedZipOutputStream(rawBos, password)
                writeEntries(
                    { name ->
                        com.tzangzen.meishiire.util.ZipEncryptionUtil.putEncryptedEntry(encZos, name)
                        encZos
                    },
                    { encZos.closeEntry() }
                )
                encZos.close()
            } catch (t: Throwable) {
                try {
                    rawBos.close()
                } catch (_: Throwable) {}
                if (destZipFile.exists()) {
                    destZipFile.delete()
                }
                throw t
            }
        }

        return manifest
    }

    /**
     * Validate ZIP structure and read manifest; throws VersionIncompatibleException if newer than app
     */
    fun validateAndReadManifest(
        context: Context,
        zipUri: Uri,
        password: CharArray? = null
    ): BackupManifest {
        if (password == null) {
            val probe = context.contentResolver.openInputStream(zipUri)?.use { raw ->
                com.tzangzen.meishiire.util.ZipEncryptionUtil.probeFormat(raw)
            } ?: throw IllegalArgumentException("Cannot open backup URI")
            if (probe == com.tzangzen.meishiire.util.ZipProbeResult.ZIP_ENCRYPTED) {
                throw EncryptedBackupPasswordRequiredException()
            }
        }

        var manifest: BackupManifest? = null
        var hasDataFile = false

        context.contentResolver.openInputStream(zipUri)?.use { raw ->
            val inStream = BufferedInputStream(raw)
            com.tzangzen.meishiire.util.ZipEncryptionUtil.forEachZipEntry(inStream, password) { entryName, _, entryStream ->
                when (entryName) {
                    MANIFEST_ENTRY_NAME -> {
                        val jsonText = entryStream.reader(Charsets.UTF_8).readText()
                        val json = JSONObject(jsonText)
                        manifest = BackupManifest(
                            backupFormatVersion = json.optInt("backup_format_version", 1),
                            dbVersion = json.optInt("db_version", 1),
                            createdAt = json.optString("created_at", "-"),
                            cardCount = json.optInt("card_count", 0)
                        )
                    }
                    DATA_ENTRY_NAME -> {
                        hasDataFile = true
                    }
                }
                true
            }
        } ?: throw IllegalArgumentException("Cannot open backup URI")

        val validManifest = manifest ?: throw IllegalArgumentException("Missing $MANIFEST_ENTRY_NAME")
        if (!hasDataFile) {
            throw IllegalArgumentException("Missing $DATA_ENTRY_NAME")
        }

        if (validManifest.dbVersion > MeishiDatabaseHelper.DATABASE_VERSION ||
            validManifest.backupFormatVersion > CURRENT_BACKUP_FORMAT_VERSION
        ) {
            throw VersionIncompatibleException(validManifest.dbVersion, validManifest.backupFormatVersion)
        }

        return validManifest
    }

    /**
     * Execute restore (overwrite or merge)
     */
    suspend fun executeRestore(
        context: Context,
        zipUri: Uri,
        isOverwrite: Boolean,
        isRollback: Boolean = false,
        password: CharArray? = null,
        onProgress: ((stage: Int, current: Int, total: Int) -> Unit)? = null,
        onDuplicateReview: ((active: Boolean) -> Unit)? = null,
        dialogContext: Context = context
    ): RestoreResult = withContext(Dispatchers.IO) {
        // 1. Pre-check (when password is null, probeFormat runs before snapshot, photos, or DB writes)
        onProgress?.invoke(1, 0, 1)
        val manifest = validateAndReadManifest(context, zipUri, password)
        onProgress?.invoke(1, 1, 1)

        val dbHelper = MeishiDatabaseHelper(context)
        val imageDir = File(context.filesDir, "meishi_images").apply {
            if (!exists()) mkdirs()
        }
        val canonicalImageDirPath = imageDir.canonicalPath

        // 2. For overwrite mode, create a rollback snapshot in cache first
        val tempSnapshotZip = if (isOverwrite && !isRollback) {
            val cacheSnapshotDir = File(context.cacheDir, "temp_backup").apply {
                if (!exists()) mkdirs()
            }
            val snapshotFile = File(cacheSnapshotDir, "pre_overwrite_snapshot.zip")
            if (snapshotFile.exists()) snapshotFile.delete()
            createBackupZip(
                context,
                snapshotFile,
                onProgress = { s, c, t -> onProgress?.invoke(2, backupOverallPercent(s, c, t), 100) },
                password = null
            )
            onProgress?.invoke(2, 100, 100)
            snapshotFile
        } else null

        // 3. Extract and parse backup contents
        val db = dbHelper.writableDatabase
        var transactionStarted = false
        val extractedFileMap = mutableMapOf<String, String>()
        var restoredPhotos = 0
        var committed = false

        try {
            var dataJsonText = ""

            onProgress?.invoke(3, 0, 100)
            val zipSize = queryZipSize(context, zipUri)
            var lastPhotoPct = -1
            context.contentResolver.openInputStream(zipUri)?.use { raw ->
                val inStream = if (onProgress != null && zipSize > 0) {
                    BufferedInputStream(
                        CountingInputStream(raw) { bytes ->
                            val pct = (bytes * 100 / zipSize).toInt().coerceIn(0, 100)
                            if (pct != lastPhotoPct) {
                                lastPhotoPct = pct
                                onProgress.invoke(3, pct, 100)
                            }
                        }
                    )
                } else {
                    BufferedInputStream(raw)
                }
                com.tzangzen.meishiire.util.ZipEncryptionUtil.forEachZipEntry(inStream, password) { entryName, isDirectory, entryStream ->
                    if (entryName == DATA_ENTRY_NAME) {
                        dataJsonText = entryStream.reader(Charsets.UTF_8).readText()
                    } else if (entryName.startsWith(IMAGES_DIR_ENTRY_PREFIX) && !isDirectory) {
                        val rawFileName = entryName.removePrefix(IMAGES_DIR_ENTRY_PREFIX)
                        if (rawFileName.isNotBlank()) {
                            val targetDestFile = File(imageDir, rawFileName)
                            val canonicalDestPath = targetDestFile.canonicalPath
                            if (!canonicalDestPath.startsWith(canonicalImageDirPath + File.separator)) {
                                throw SecurityException("Illegal ZIP entry detected: $entryName")
                            }

                            val finalDestFile = if (!isOverwrite && targetDestFile.exists()) {
                                val ext = targetDestFile.extension.let { if (it.isNotBlank()) ".$it" else "" }
                                val nameWithoutExt = targetDestFile.nameWithoutExtension
                                File(imageDir, "${nameWithoutExt}_restored_${System.currentTimeMillis()}$ext")
                            } else {
                                targetDestFile
                            }

                            FileOutputStream(finalDestFile).use { fos ->
                                entryStream.copyTo(fos)
                            }
                            extractedFileMap[rawFileName] = finalDestFile.absolutePath
                            restoredPhotos++
                        }
                    }
                    true
                }
            }
            onProgress?.invoke(3, 100, 100)

            if (dataJsonText.isBlank()) {
                throw IllegalArgumentException("Data file is empty in backup")
            }

            val dataArray: JSONArray
            val relationsArray: JSONArray?

            if (dataJsonText.trim().startsWith("{")) {
                val rootJson = JSONObject(dataJsonText)
                dataArray = rootJson.optJSONArray("cards") ?: JSONArray()
                relationsArray = rootJson.optJSONArray("relations")
            } else {
                dataArray = JSONArray(dataJsonText)
                relationsArray = null
            }

            val idMap = mutableMapOf<Long, Long>()
            var added = 0
            var merged = 0
            var skipped = 0

            // Pre-parse all cards pending restore
            val pendingCards = mutableListOf<Pair<JSONObject, Meishi>>()
            for (i in 0 until dataArray.length()) {
                val obj = dataArray.optJSONObject(i) ?: continue
                val card = meishiFromBackupJson(obj, extractedFileMap)
                if (card.lastName.isBlank()) {
                    skipped++
                } else {
                    pendingCards.add(Pair(obj, card))
                }
            }

            // Non-overwrite restore: duplicate detection and user choices

            val plannedOperations = mutableListOf<RestoreDecision>()
            val n = pendingCards.size

            if (!isOverwrite) {
                if (n == 0) {
                    onProgress?.invoke(4, 0, 0)
                }
                val existingCards = dbHelper.getAllMeishi().toMutableList()
                val latestById = existingCards.associateBy { it.id }.toMutableMap()
                val suspectList = mutableListOf<Triple<JSONObject, Meishi, DuplicateCheckResult>>()

                for ((i, item) in pendingCards.withIndex()) {
                    val tempCard = item.second.copy(id = -(i + 1L))
                    val dupResult = MeishiDuplicateDetector.findTopDuplicate(context, tempCard, existingCards)
                        ?: existingCards.firstOrNull { isSameCardContent(it, tempCard) }?.let { matched ->
                            val reasons = buildList {
                                add(context.getString(R.string.dup_reason_name))
                                if (tempCard.company.isNotBlank()) {
                                    add(context.getString(R.string.dup_reason_company))
                                }
                            }
                            DuplicateCheckResult(matchedCard = matched, score = 100, reasons = reasons)
                        }
                    if (dupResult != null) {
                        suspectList.add(Triple(item.first, tempCard, dupResult))
                    } else {
                        plannedOperations.add(RestoreDecision.DirectInsert(item.first, tempCard))
                        existingCards.add(tempCard)
                        latestById[tempCard.id] = tempCard
                    }
                    onProgress?.invoke(4, i + 1, 2 * n)
                }

                if (suspectList.isNotEmpty()) {
                    onDuplicateReview?.invoke(true)
                    var batchPolicy: String? = null
                    val totalDups = suspectList.size

                    for ((idx, suspectItem) in suspectList.withIndex()) {
                        val (obj, incomingCard, dupResult) = suspectItem
                        val matchedCard = latestById[dupResult.matchedCard.id] ?: dupResult.matchedCard
                        val isNameOnly = dupResult.reasons.size == 1 && dupResult.reasons[0] == context.getString(R.string.dup_reason_name)

                        // Batch policy (name-only matches always require confirmation)
                        if (!isNameOnly && batchPolicy != null) {
                            when (batchPolicy) {
                                "MERGE" -> {
                                    val mergedCard = mergeRestoredCard(matchedCard, incomingCard, emptyMap())
                                    plannedOperations.add(RestoreDecision.Merge(obj, matchedCard, mergedCard))
                                    latestById[matchedCard.id] = mergedCard
                                    continue
                                }
                                "KEEP" -> {
                                    plannedOperations.add(RestoreDecision.DirectInsert(obj, incomingCard))
                                    continue
                                }
                                "SKIP" -> {
                                    plannedOperations.add(RestoreDecision.Skip(obj, matchedCard.id))
                                    continue
                                }
                            }
                        }

                        val (reasonItems, _) = DuplicateDiffEngine.analyzeDuplicateReasons(context, dupResult.matchedCard, incomingCard)

                        val userChoice = withContext(Dispatchers.Main) {
                            suspendCancellableCoroutine<DuplicateUserChoice> { cont ->
                                val dialog = DuplicateDiffDialog(
                                    context = dialogContext,
                                    existing = matchedCard,
                                    incoming = incomingCard,
                                    reasons = reasonItems,
                                    isNameOnlyMatch = isNameOnly,
                                    currentIndex = idx + 1,
                                    totalDuplicates = totalDups,
                                    scenario = DuplicateScenario.BACKUP_RESTORE,
                                    onDecision = { choice ->
                                        if (cont.isActive) cont.resume(choice)
                                    }
                                )
                                dialog.show()
                            }
                        }

                        when (userChoice) {
                            is DuplicateUserChoice.Merge -> {
                                val mergedCard = mergeRestoredCard(matchedCard, incomingCard, userChoice.fieldChoices)
                                plannedOperations.add(RestoreDecision.Merge(obj, matchedCard, mergedCard))
                                latestById[matchedCard.id] = mergedCard
                                if (userChoice.applyToRest) batchPolicy = "MERGE"
                            }
                            is DuplicateUserChoice.KeepBoth -> {
                                plannedOperations.add(RestoreDecision.DirectInsert(obj, incomingCard))
                                if (userChoice.applyToRest) batchPolicy = "KEEP"
                            }
                            is DuplicateUserChoice.Skip -> {
                                plannedOperations.add(RestoreDecision.Skip(obj, if (isNameOnly) null else matchedCard.id))
                                if (userChoice.applyToRest) batchPolicy = "SKIP"
                            }
                            is DuplicateUserChoice.Abort -> {
                                tempSnapshotZip?.delete()
                                if (!isOverwrite) deleteFilesQuietly(extractedFileMap.values)
                                return@withContext RestoreResult(addedCount = 0, mergedCount = 0, skippedCount = 0, restoredPhotosCount = 0, isAborted = true)
                            }
                        }
                    }
                    onDuplicateReview?.invoke(false)
                }
            }

            // 4. Begin write transaction
            db.beginTransaction()
            transactionStarted = true

            if (isOverwrite) {
                db.delete(MeishiDatabaseHelper.TABLE_MEMOS, null, null)
                db.delete(MeishiDatabaseHelper.TABLE_RELATIONS, null, null)
                db.delete(MeishiDatabaseHelper.TABLE_NAME, null, null)

                onProgress?.invoke(4, 0, pendingCards.size)
                for (item in pendingCards) {
                    val obj = item.first
                    val card = item.second
                    val newId = dbHelper.insertMeishi(card)
                    added++

                    val originalId = obj.optLong("id", -1L)
                    if (originalId > 0 && newId > 0) { idMap[originalId] = newId }

                    val memosArr = obj.optJSONArray("meetingMemos")
                    if (memosArr != null && newId > 0) {
                        for (mIdx in 0 until memosArr.length()) {
                            val mObj = memosArr.optJSONObject(mIdx) ?: continue
                            dbHelper.insertMeetingMemo(
                                MeetingMemo(
                                    meishiId = newId,
                                    meetingDate = mObj.optString("meetingDate", ""),
                                    location = mObj.optString("location", ""),
                                    notes = mObj.optString("notes", ""),
                                    followUp = mObj.optString("followUp", ""),
                                    createdAt = mObj.optString("createdAt", "")
                                )
                            )
                        }
                    }
                    onProgress?.invoke(4, added, pendingCards.size)
                }
            } else {
                val tempToNew = mutableMapOf<Long, Long>()
                for ((j, op) in plannedOperations.withIndex()) {
                    when (op) {
                        is RestoreDecision.DirectInsert -> {
                            val newId = dbHelper.insertMeishi(op.card)
                            added++
                            if (newId > 0) {
                                tempToNew[op.card.id] = newId
                            }
                            val originalId = op.obj.optLong("id", -1L)
                            if (originalId > 0 && newId > 0) { idMap[originalId] = newId }
                            insertMemosForCard(dbHelper, op.obj, newId)
                        }
                        is RestoreDecision.Merge -> {
                            val targetId = resolveRestoredId(op.updatedCard.id, tempToNew)
                                ?: throw IllegalStateException("Merge target was not restored")
                            dbHelper.updateMeishi(op.updatedCard.copy(id = targetId))
                            merged++
                            val originalId = op.obj.optLong("id", -1L)
                            if (originalId > 0 && targetId > 0) { idMap[originalId] = targetId }
                            insertMemosForCard(dbHelper, op.obj, targetId)
                        }
                        is RestoreDecision.Skip -> {
                            skipped++
                            val originalId = op.obj.optLong("id", -1L)
                            val matchedId = op.matchedId?.let { resolveRestoredId(it, tempToNew) }
                            if (originalId > 0 && matchedId != null && matchedId > 0) {
                                idMap[originalId] = matchedId
                            }
                        }
                    }
                    onProgress?.invoke(4, n + j + 1, 2 * n)
                }
            }

            // Restore card relations
            val relsArr = relationsArray
            if (relsArr != null) {
                for (rIdx in 0 until relsArr.length()) {
                    val rObj = relsArr.optJSONObject(rIdx) ?: continue
                    val oldFrom = rObj.optLong("fromMeishiId", -1L)
                    val oldTo = rObj.optLong("toMeishiId", -1L)
                    val mapped = mapBackupRelation(oldFrom, oldTo, idMap) ?: continue
                    dbHelper.insertRelation(
                        fromId = mapped.first,
                        toId = mapped.second,
                        relationType = rObj.optString("relationType", ""),
                        createdAt = rObj.optString("createdAt", "")
                    )
                }
            }

            db.setTransactionSuccessful()
            db.endTransaction()
            transactionStarted = false
            committed = true

            if (!isOverwrite) {
                val kept = plannedOperations.mapNotNull {
                    when (it) {
                        is RestoreDecision.DirectInsert -> it.card
                        is RestoreDecision.Merge -> it.updatedCard
                        is RestoreDecision.Skip -> null
                    }
                }
                val orphans = findOrphanImagePaths(extractedFileMap.values, kept)
                deleteFilesQuietly(orphans)
                restoredPhotos = extractedFileMap.values.distinct().size - orphans.size
            } else {
                val keptAll = pendingCards.map { it.second }
                val onDisk = imageDir.listFiles()?.filter { it.isFile }?.map { it.absolutePath } ?: emptyList()
                deleteFilesQuietly(findOrphanImagePaths(onDisk, keptAll))
            }

            tempSnapshotZip?.delete()
            return@withContext RestoreResult(added, merged, skipped, restoredPhotos)
        } catch (e: Exception) {
            if (transactionStarted) {
                db.endTransaction()
            }
            if (!isOverwrite && !committed) deleteFilesQuietly(extractedFileMap.values)

            if (!isRollback && isOverwrite && tempSnapshotZip != null && tempSnapshotZip.exists()) {
                val rescueDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "restore_rescue")
                val kept = rollbackOrKeepSnapshot(tempSnapshotZip, rescueDir) { snapshot ->
                    executeRestore(context, Uri.fromFile(snapshot), isOverwrite = true, isRollback = true, password = null)
                }
                if (kept != null) {
                    throw RestoreRollbackFailedException(e.message, e, kept)
                }
            }
            throw e
        }
    }

    private fun queryZipSize(context: Context, uri: Uri): Long {
        return try {
            val queried = try {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else -1L
                    } else -1L
                } ?: -1L
            } catch (_: Exception) {
                -1L
            }
            if (queried > 0L) return queried
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L
        } catch (_: Exception) {
            -1L
        }
    }

    private fun insertMemosForCard(dbHelper: MeishiDatabaseHelper, obj: JSONObject, cardId: Long) {
        val memosArr = obj.optJSONArray("meetingMemos") ?: return
        if (cardId <= 0) return
        for (mIdx in 0 until memosArr.length()) {
            val mObj = memosArr.optJSONObject(mIdx) ?: continue
            dbHelper.insertMeetingMemo(
                MeetingMemo(
                    meishiId = cardId,
                    meetingDate = mObj.optString("meetingDate", ""),
                    location = mObj.optString("location", ""),
                    notes = mObj.optString("notes", ""),
                    followUp = mObj.optString("followUp", ""),
                    createdAt = mObj.optString("createdAt", "")
                )
            )
        }
    }
}

private class CountingInputStream(input: InputStream, private val onBytes: (Long) -> Unit) : java.io.FilterInputStream(input) {
    private var total = 0L
    override fun read(): Int { val b = super.read(); if (b >= 0) { total++; onBytes(total) }; return b }
    override fun read(b: ByteArray, off: Int, len: Int): Int { val n = super.read(b, off, len); if (n > 0) { total += n; onBytes(total) }; return n }
}

internal fun meishiToBackupJson(card: Meishi, frontRelative: String, backRelative: String): JSONObject {
    return JSONObject().apply {
        put("id", card.id)
        put("lastName", card.lastName)
        put("firstName", card.firstName)
        put("lastNameKana", card.lastNameKana)
        put("firstNameKana", card.firstNameKana)
        put("company", card.company)
        put("department", card.department)
        put("title", card.title)
        put("phoneMain", card.phoneMain)
        put("phoneDirect", card.phoneDirect)
        put("phoneMobile", card.phoneMobile)
        put("fax", card.fax)
        put("email", card.email)
        put("website", card.website)
        put("address", card.address)
        put("notes", card.notes)
        put("imageRelativePath", frontRelative)
        put("backImageRelativePath", backRelative)
        put("createdAt", card.createdAt)
        put("tags", JSONArray(card.tags))
        put("cardLang", card.cardLang.orEmpty())
    }
}

internal fun meishiFromBackupJson(obj: JSONObject, extractedFileMap: Map<String, String>): Meishi {
    val tagsList = mutableListOf<String>()
    val tagsArr = obj.optJSONArray("tags")
    if (tagsArr != null) {
        for (tIdx in 0 until tagsArr.length()) {
            val t = tagsArr.optString(tIdx, "").trim()
            if (t.isNotBlank()) tagsList.add(t)
        }
    }

    return Meishi(
        id = 0,
        lastName = obj.optString("lastName", ""),
        firstName = obj.optString("firstName", ""),
        lastNameKana = obj.optString("lastNameKana", ""),
        firstNameKana = obj.optString("firstNameKana", ""),
        company = obj.optString("company", ""),
        department = obj.optString("department", ""),
        title = obj.optString("title", ""),
        phoneMain = obj.optString("phoneMain", ""),
        phoneDirect = obj.optString("phoneDirect", ""),
        phoneMobile = obj.optString("phoneMobile", ""),
        fax = obj.optString("fax", ""),
        email = obj.optString("email", ""),
        website = obj.optString("website", ""),
        address = obj.optString("address", ""),
        notes = obj.optString("notes", ""),
        imagePath = run {
            val key = obj.optString("imageRelativePath").ifBlank { obj.optString("imageFileName", "") }
            extractedFileMap[key] ?: ""
        },
        backImagePath = run {
            val key = obj.optString("backImageRelativePath").ifBlank { obj.optString("imageBackFileName", "") }
            extractedFileMap[key] ?: ""
        },
        createdAt = obj.optString("createdAt", ""),
        tags = tagsList,
        cardLang = if (obj.isNull("cardLang")) null else obj.optString("cardLang", "").ifBlank { null }
    )
}

internal fun mergeRestoredCard(matched: Meishi, incoming: Meishi, choices: Map<String, PickSide>): Meishi {
    val base = DuplicateDiffEngine.createMergedMeishi(matched, incoming, choices).first
    val mergedTags = CsvUpdateMatcher.mergeTags(matched.tags, incoming.tags)
    val mNotes = matched.notes.trim()
    val iNotes = incoming.notes.trim()
    val mergedNotes = if (mNotes.isNotEmpty() && iNotes.isNotEmpty() && mNotes != iNotes && !mNotes.contains(iNotes)) {
        matched.notes + "\n" + incoming.notes
    } else {
        base.notes
    }
    return base.copy(tags = mergedTags, notes = mergedNotes)
}

internal fun isSameCardContent(a: Meishi, b: Meishi): Boolean =
    a.lastName == b.lastName &&
        a.firstName == b.firstName &&
        a.lastNameKana == b.lastNameKana &&
        a.firstNameKana == b.firstNameKana &&
        a.company == b.company &&
        a.department == b.department &&
        a.title == b.title &&
        a.phoneMain == b.phoneMain &&
        a.phoneDirect == b.phoneDirect &&
        a.phoneMobile == b.phoneMobile &&
        a.fax == b.fax &&
        a.email == b.email &&
        a.website == b.website &&
        a.address == b.address

internal fun resolveRestoredId(id: Long, tempToNew: Map<Long, Long>): Long? =
    if (id > 0L) id else tempToNew[id]

internal fun mapBackupRelation(oldFrom: Long, oldTo: Long, idMap: Map<Long, Long>): Pair<Long, Long>? {
    val newFrom = idMap[oldFrom] ?: return null
    val newTo = idMap[oldTo] ?: return null
    return if (newFrom > 0 && newTo > 0 && newFrom != newTo) {
        Pair(newFrom, newTo)
    } else {
        null
    }
}

internal fun findOrphanImagePaths(extractedPaths: Collection<String>, keptCards: List<Meishi>): List<String> {
    val kept = HashSet<String>()
    for (card in keptCards) {
        if (card.imagePath.isNotEmpty()) kept.add(card.imagePath)
        if (card.backImagePath.isNotEmpty()) kept.add(card.backImagePath)
    }
    return extractedPaths.distinct().filter { it !in kept }
}

private fun deleteFilesQuietly(paths: Collection<String>) {
    for (path in paths) {
        try {
            File(path).delete()
        } catch (_: Exception) {
        }
    }
}

/** On rollback success, delete snapshot and return null; on failure, keep snapshot (moved to rescueDir if possible) and return its path. */
internal suspend fun rollbackOrKeepSnapshot(
    snapshot: File,
    rescueDir: File,
    rollback: suspend (File) -> Unit
): File? {
    try {
        rollback(snapshot)
        snapshot.delete()
        return null
    } catch (_: Exception) {
    }

    val target = File(rescueDir, snapshot.name)
    return try {
        rescueDir.mkdirs()
        if (target.canonicalFile == snapshot.canonicalFile) {
            return snapshot
        }
        if (target.exists()) {
            target.delete()
        }
        if (snapshot.renameTo(target)) {
            target
        } else {
            snapshot.copyTo(target, overwrite = true)
            snapshot.delete()
            target
        }
    } catch (_: Exception) {
        snapshot
    }
}
