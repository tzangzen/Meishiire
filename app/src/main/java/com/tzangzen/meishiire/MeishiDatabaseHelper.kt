package com.tzangzen.meishiire

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray

class MeishiDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        // Relations table
        const val TABLE_RELATIONS = "meishi_relations"
        const val COL_REL_ID = "id"
        const val COL_REL_FROM_ID = "from_meishi_id"
        const val COL_REL_TO_ID = "to_meishi_id"
        const val COL_REL_TYPE = "relation_type"
        const val COL_REL_CREATED_AT = "created_at"

        const val DATABASE_NAME = "meishiire.db"
        const val DATABASE_VERSION = 6
        const val TABLE_NAME = "meishi"

        const val COL_ID = "id"
        const val COL_LAST_NAME = "last_name"
        const val COL_FIRST_NAME = "first_name"
        const val COL_LAST_NAME_KANA = "last_name_kana"
        const val COL_FIRST_NAME_KANA = "first_name_kana"
        const val COL_COMPANY = "company"
        const val COL_DEPARTMENT = "department"
        const val COL_TITLE = "title"
        const val COL_PHONE_MAIN = "phone_main"
        const val COL_PHONE_DIRECT = "phone_direct"
        const val COL_PHONE_MOBILE = "phone_mobile"
        const val COL_FAX = "fax"
        const val COL_EMAIL = "email"
        const val COL_WEBSITE = "website"
        const val COL_ADDRESS = "address"
        const val COL_NOTES = "notes"
        const val COL_IMAGE_PATH = "image_path"
        const val COL_BACK_IMAGE_PATH = "back_image_path"
        const val COL_CREATED_AT = "created_at"
        const val COL_TAGS = "tags"
        const val COL_CARD_LANG = "card_lang"

        // Meeting memos table
        const val TABLE_MEMOS = "meeting_memos"
        const val COL_MEMO_ID = "id"
        const val COL_MEMO_MEISHI_ID = "meishi_id"
        const val COL_MEMO_MEETING_DATE = "meeting_date"
        const val COL_MEMO_LOCATION = "location"
        const val COL_MEMO_NOTES = "notes"
        const val COL_MEMO_FOLLOW_UP = "follow_up"
        const val COL_MEMO_CREATED_AT = "created_at"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createMeishiSql = """
            CREATE TABLE $TABLE_NAME (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_LAST_NAME TEXT NOT NULL,
                $COL_FIRST_NAME TEXT,
                $COL_LAST_NAME_KANA TEXT,
                $COL_FIRST_NAME_KANA TEXT,
                $COL_COMPANY TEXT,
                $COL_DEPARTMENT TEXT,
                $COL_TITLE TEXT,
                $COL_PHONE_MAIN TEXT,
                $COL_PHONE_DIRECT TEXT,
                $COL_PHONE_MOBILE TEXT,
                $COL_FAX TEXT,
                $COL_EMAIL TEXT,
                $COL_WEBSITE TEXT,
                $COL_ADDRESS TEXT,
                $COL_NOTES TEXT,
                $COL_IMAGE_PATH TEXT,
                $COL_BACK_IMAGE_PATH TEXT,
                $COL_CREATED_AT TEXT,
                $COL_TAGS TEXT NOT NULL DEFAULT '[]',
                $COL_CARD_LANG TEXT DEFAULT NULL
            )
        """.trimIndent()
        db.execSQL(createMeishiSql)

        createMemosTable(db)
        createRelationsTable(db)
    }

    private fun createRelationsTable(db: SQLiteDatabase) {
        val createRelationsSql = """
            CREATE TABLE IF NOT EXISTS $TABLE_RELATIONS (
                $COL_REL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_REL_FROM_ID INTEGER NOT NULL,
                $COL_REL_TO_ID INTEGER NOT NULL,
                $COL_REL_TYPE TEXT,
                $COL_REL_CREATED_AT TEXT,
                FOREIGN KEY($COL_REL_FROM_ID) REFERENCES $TABLE_NAME($COL_ID) ON DELETE CASCADE,
                FOREIGN KEY($COL_REL_TO_ID) REFERENCES $TABLE_NAME($COL_ID) ON DELETE CASCADE
            )
        """.trimIndent()
        db.execSQL(createRelationsSql)
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_rel_from ON $TABLE_RELATIONS($COL_REL_FROM_ID)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_rel_to ON $TABLE_RELATIONS($COL_REL_TO_ID)")
    }

    private fun createMemosTable(db: SQLiteDatabase) {
        val createMemosSql = """
            CREATE TABLE IF NOT EXISTS $TABLE_MEMOS (
                $COL_MEMO_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_MEMO_MEISHI_ID INTEGER NOT NULL,
                $COL_MEMO_MEETING_DATE TEXT,
                $COL_MEMO_LOCATION TEXT,
                $COL_MEMO_NOTES TEXT,
                $COL_MEMO_FOLLOW_UP TEXT,
                $COL_MEMO_CREATED_AT TEXT,
                FOREIGN KEY($COL_MEMO_MEISHI_ID) REFERENCES $TABLE_NAME($COL_ID) ON DELETE CASCADE
            )
        """.trimIndent()
        db.execSQL(createMemosSql)
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_memo_meishi_id ON $TABLE_MEMOS($COL_MEMO_MEISHI_ID)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Ensure schema is complete without losing data when upgrading from any legacy version (v1-v4) to v5
        val existingColumns = mutableSetOf<String>()
        try {
            db.rawQuery("PRAGMA table_info($TABLE_NAME)", null).use { cursor ->
                val nameIdx = cursor.getColumnIndex("name")
                if (nameIdx != -1) {
                    while (cursor.moveToNext()) {
                        existingColumns.add(cursor.getString(nameIdx))
                    }
                }
            }
        } catch (_: Exception) {}

        // Run onCreate directly if the main table does not exist
        if (existingColumns.isEmpty()) {
            onCreate(db)
            return
        }

        // Idempotently add any missing columns
        val columnsToEnsure = mapOf(
            COL_FIRST_NAME to "TEXT",
            COL_LAST_NAME_KANA to "TEXT",
            COL_FIRST_NAME_KANA to "TEXT",
            COL_COMPANY to "TEXT",
            COL_DEPARTMENT to "TEXT",
            COL_TITLE to "TEXT",
            COL_PHONE_MAIN to "TEXT",
            COL_PHONE_DIRECT to "TEXT",
            COL_PHONE_MOBILE to "TEXT",
            COL_FAX to "TEXT",
            COL_EMAIL to "TEXT",
            COL_WEBSITE to "TEXT",
            COL_ADDRESS to "TEXT",
            COL_NOTES to "TEXT",
            COL_IMAGE_PATH to "TEXT",
            COL_BACK_IMAGE_PATH to "TEXT",
            COL_CREATED_AT to "TEXT",
            COL_CARD_LANG to "TEXT",
            COL_TAGS to "TEXT NOT NULL DEFAULT '[]'"
        )

        for ((col, typeDef) in columnsToEnsure) {
            if (!existingColumns.contains(col)) {
                try {
                    db.execSQL("ALTER TABLE $TABLE_NAME ADD COLUMN $col $typeDef")
                } catch (_: Exception) {}
            }
        }

        // Ensure child tables and indexes exist
        createMemosTable(db)
        createRelationsTable(db)
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        if (!db.isReadOnly) {
            db.setForeignKeyConstraintsEnabled(true)
        }
    }

    // --- Meishi CRUD ---
    fun insertMeishi(meishi: Meishi): Long {
        val db = writableDatabase
        val values = meishiToContentValues(meishi)
        return db.insert(TABLE_NAME, null, values)
    }

    fun updateMeishi(meishi: Meishi): Int {
        val db = writableDatabase
        val values = meishiToContentValues(meishi)
        return db.update(TABLE_NAME, values, "$COL_ID = ?", arrayOf(meishi.id.toString()))
    }

    /**
     * Transactionally batch-delete cards and related data.
     * @param ids Card IDs to delete
     * @return Pair(deleted card count, image paths to remove from disk)
     */
    fun batchDeleteMeishi(ids: Set<Long>): Pair<Int, List<String>> {
        if (ids.isEmpty()) return Pair(0, emptyList())
        val db = writableDatabase
        val imagesToDelete = mutableListOf<String>()
        var deletedCount = 0

        db.beginTransaction()
        try {
            // 1. Collect local image file paths for cards to delete
            val idListStr = ids.joinToString(",")
            val cursor = db.rawQuery("SELECT $COL_IMAGE_PATH, $COL_BACK_IMAGE_PATH FROM $TABLE_NAME WHERE $COL_ID IN ($idListStr)", null)
            cursor.use { c ->
                val frontIdx = c.getColumnIndex(COL_IMAGE_PATH)
                val backIdx = c.getColumnIndex(COL_BACK_IMAGE_PATH)
                while (c.moveToNext()) {
                    if (frontIdx != -1) {
                        val path = c.getString(frontIdx)
                        if (!path.isNullOrBlank()) imagesToDelete.add(path)
                    }
                    if (backIdx != -1) {
                        val backPath = c.getString(backIdx)
                        if (!backPath.isNullOrBlank()) imagesToDelete.add(backPath)
                    }
                }
            }

            // 2. Cascade-delete meeting memos
            db.execSQL("DELETE FROM $TABLE_MEMOS WHERE $COL_MEMO_MEISHI_ID IN ($idListStr)")

            // 3. Cascade-delete relations in both directions
            db.execSQL("DELETE FROM $TABLE_RELATIONS WHERE $COL_REL_FROM_ID IN ($idListStr) OR $COL_REL_TO_ID IN ($idListStr)")

            // 4. Delete cards from the main table
            deletedCount = db.delete(TABLE_NAME, "$COL_ID IN ($idListStr)", null)

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        return Pair(deletedCount, imagesToDelete)
    }

    fun deleteMeishi(id: Long): Int {
        val db = writableDatabase
        db.delete(TABLE_MEMOS, "$COL_MEMO_MEISHI_ID = ?", arrayOf(id.toString()))
        db.delete(TABLE_RELATIONS, "$COL_REL_FROM_ID = ? OR $COL_REL_TO_ID = ?", arrayOf(id.toString(), id.toString()))
        return db.delete(TABLE_NAME, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun getMeishiById(id: Long): Meishi? {
        val db = readableDatabase
        val cursor = db.query(TABLE_NAME, null, "$COL_ID = ?", arrayOf(id.toString()), null, null, null)
        return cursor.use {
            if (it.moveToFirst()) parseMeishi(it) else null
        }
    }

    fun getAllMeishi(): List<Meishi> {
        val list = mutableListOf<Meishi>()
        val db = readableDatabase
        val cursor = db.query(TABLE_NAME, null, null, null, null, null, "$COL_CREATED_AT DESC")
        cursor.use {
            while (it.moveToNext()) {
                list.add(parseMeishi(it))
            }
        }
        return list
    }

    // --- Meeting Memos CRUD ---
    fun insertMeetingMemo(memo: MeetingMemo): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_MEMO_MEISHI_ID, memo.meishiId)
            put(COL_MEMO_MEETING_DATE, memo.meetingDate)
            put(COL_MEMO_LOCATION, memo.location)
            put(COL_MEMO_NOTES, memo.notes)
            put(COL_MEMO_FOLLOW_UP, memo.followUp)
            put(COL_MEMO_CREATED_AT, memo.createdAt)
        }
        return db.insert(TABLE_MEMOS, null, values)
    }

    fun updateMeetingMemo(memo: MeetingMemo): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_MEMO_MEETING_DATE, memo.meetingDate)
            put(COL_MEMO_LOCATION, memo.location)
            put(COL_MEMO_NOTES, memo.notes)
            put(COL_MEMO_FOLLOW_UP, memo.followUp)
        }
        return db.update(TABLE_MEMOS, values, "$COL_MEMO_ID = ?", arrayOf(memo.id.toString()))
    }

    fun deleteMeetingMemo(id: Long): Int {
        val db = writableDatabase
        return db.delete(TABLE_MEMOS, "$COL_MEMO_ID = ?", arrayOf(id.toString()))
    }

    fun getMeetingMemosForMeishi(meishiId: Long): List<MeetingMemo> {
        val list = mutableListOf<MeetingMemo>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_MEMOS,
            null,
            "$COL_MEMO_MEISHI_ID = ?",
            arrayOf(meishiId.toString()),
            null,
            null,
            "$COL_MEMO_MEETING_DATE DESC, $COL_MEMO_CREATED_AT DESC"
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    MeetingMemo(
                        id = it.getLong(it.getColumnIndexOrThrow(COL_MEMO_ID)),
                        meishiId = it.getLong(it.getColumnIndexOrThrow(COL_MEMO_MEISHI_ID)),
                        meetingDate = it.getString(it.getColumnIndexOrThrow(COL_MEMO_MEETING_DATE)) ?: "",
                        location = it.getString(it.getColumnIndexOrThrow(COL_MEMO_LOCATION)) ?: "",
                        notes = it.getString(it.getColumnIndexOrThrow(COL_MEMO_NOTES)) ?: "",
                        followUp = it.getString(it.getColumnIndexOrThrow(COL_MEMO_FOLLOW_UP)) ?: "",
                        createdAt = it.getString(it.getColumnIndexOrThrow(COL_MEMO_CREATED_AT)) ?: ""
                    )
                )
            }
        }
        return list
    }

    private fun meishiToContentValues(meishi: Meishi): ContentValues {
        return ContentValues().apply {
            put(COL_LAST_NAME, meishi.lastName)
            put(COL_FIRST_NAME, meishi.firstName)
            put(COL_LAST_NAME_KANA, meishi.lastNameKana)
            put(COL_FIRST_NAME_KANA, meishi.firstNameKana)
            put(COL_COMPANY, meishi.company)
            put(COL_DEPARTMENT, meishi.department)
            put(COL_TITLE, meishi.title)
            put(COL_PHONE_MAIN, meishi.phoneMain)
            put(COL_PHONE_DIRECT, meishi.phoneDirect)
            put(COL_PHONE_MOBILE, meishi.phoneMobile)
            put(COL_FAX, meishi.fax)
            put(COL_EMAIL, meishi.email)
            put(COL_WEBSITE, meishi.website)
            put(COL_ADDRESS, meishi.address)
            put(COL_NOTES, meishi.notes)
            put(COL_IMAGE_PATH, meishi.imagePath)
            put(COL_BACK_IMAGE_PATH, meishi.backImagePath)
            put(COL_CREATED_AT, meishi.createdAt)
            put(COL_TAGS, JSONArray(meishi.tags).toString())
            put(COL_CARD_LANG, meishi.cardLang)
        }
    }

    private fun parseMeishi(cursor: Cursor): Meishi {
        val tagsJsonStr = try {
            val idx = cursor.getColumnIndex(COL_TAGS)
            if (idx != -1) cursor.getString(idx) ?: "[]" else "[]"
        } catch (_: Exception) {
            "[]"
        }

        val tagList = mutableListOf<String>()
        try {
            val arr = JSONArray(tagsJsonStr)
            for (i in 0 until arr.length()) {
                val t = arr.optString(i, "").trim()
                if (t.isNotEmpty() && !tagList.contains(t)) tagList.add(t)
            }
        } catch (_: Exception) {}

        return Meishi(
            id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
            lastName = cursor.getString(cursor.getColumnIndexOrThrow(COL_LAST_NAME)) ?: "",
            firstName = cursor.getString(cursor.getColumnIndexOrThrow(COL_FIRST_NAME)) ?: "",
            lastNameKana = cursor.getString(cursor.getColumnIndexOrThrow(COL_LAST_NAME_KANA)) ?: "",
            firstNameKana = cursor.getString(cursor.getColumnIndexOrThrow(COL_FIRST_NAME_KANA)) ?: "",
            company = cursor.getString(cursor.getColumnIndexOrThrow(COL_COMPANY)) ?: "",
            department = cursor.getString(cursor.getColumnIndexOrThrow(COL_DEPARTMENT)) ?: "",
            title = cursor.getString(cursor.getColumnIndexOrThrow(COL_TITLE)) ?: "",
            phoneMain = cursor.getString(cursor.getColumnIndexOrThrow(COL_PHONE_MAIN)) ?: "",
            phoneDirect = cursor.getString(cursor.getColumnIndexOrThrow(COL_PHONE_DIRECT)) ?: "",
            phoneMobile = cursor.getString(cursor.getColumnIndexOrThrow(COL_PHONE_MOBILE)) ?: "",
            fax = cursor.getString(cursor.getColumnIndexOrThrow(COL_FAX)) ?: "",
            email = cursor.getString(cursor.getColumnIndexOrThrow(COL_EMAIL)) ?: "",
            website = cursor.getString(cursor.getColumnIndexOrThrow(COL_WEBSITE)) ?: "",
            address = cursor.getString(cursor.getColumnIndexOrThrow(COL_ADDRESS)) ?: "",
            notes = cursor.getString(cursor.getColumnIndexOrThrow(COL_NOTES)) ?: "",
            imagePath = cursor.getString(cursor.getColumnIndexOrThrow(COL_IMAGE_PATH)) ?: "",
            backImagePath = cursor.getString(cursor.getColumnIndexOrThrow(COL_BACK_IMAGE_PATH)) ?: "",
            createdAt = cursor.getString(cursor.getColumnIndexOrThrow(COL_CREATED_AT)) ?: "",
            tags = tagList,
            cardLang = try {
                val idx = cursor.getColumnIndex(COL_CARD_LANG)
                if (idx != -1 && !cursor.isNull(idx)) cursor.getString(idx) else null
            } catch (_: Exception) { null }
        )
    }

    // --- Meishi Relations CRUD ---
    fun insertRelation(fromId: Long, toId: Long, relationType: String, createdAt: String): Long {
        if (fromId == toId) return -1
        val db = writableDatabase
        val checkCursor = db.query(
            TABLE_RELATIONS,
            arrayOf(COL_REL_ID),
            "($COL_REL_FROM_ID = ? AND $COL_REL_TO_ID = ?) OR ($COL_REL_FROM_ID = ? AND $COL_REL_TO_ID = ?)",
            arrayOf(fromId.toString(), toId.toString(), toId.toString(), fromId.toString()),
            null, null, null
        )
        val exists = checkCursor.use { it.moveToFirst() }
        if (exists) return -1

        val values = ContentValues().apply {
            put(COL_REL_FROM_ID, fromId)
            put(COL_REL_TO_ID, toId)
            put(COL_REL_TYPE, relationType)
            put(COL_REL_CREATED_AT, createdAt)
        }
        return db.insert(TABLE_RELATIONS, null, values)
    }

    fun deleteRelation(relationId: Long): Int {
        val db = writableDatabase
        return db.delete(TABLE_RELATIONS, "$COL_REL_ID = ?", arrayOf(relationId.toString()))
    }

    fun getRelationsForMeishi(meishiId: Long): List<RelatedMeishiItem> {
        val result = mutableListOf<RelatedMeishiItem>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_RELATIONS,
            null,
            "$COL_REL_FROM_ID = ? OR $COL_REL_TO_ID = ?",
            arrayOf(meishiId.toString(), meishiId.toString()),
            null, null, "$COL_REL_CREATED_AT DESC"
        )
        val rawList = mutableListOf<Triple<Long, Long, String>>()
        cursor.use {
            while (it.moveToNext()) {
                val relId = it.getLong(it.getColumnIndexOrThrow(COL_REL_ID))
                val fromId = it.getLong(it.getColumnIndexOrThrow(COL_REL_FROM_ID))
                val toId = it.getLong(it.getColumnIndexOrThrow(COL_REL_TO_ID))
                val type = it.getString(it.getColumnIndexOrThrow(COL_REL_TYPE)) ?: ""
                val otherId = if (fromId == meishiId) toId else fromId
                rawList.add(Triple(relId, otherId, type))
            }
        }

        rawList.forEach { (relId, targetId, type) ->
            val targetCard = getMeishiById(targetId)
            if (targetCard != null) {
                result.add(RelatedMeishiItem(relId, targetCard, type, true))
            }
        }
        return result
    }

    fun getAllRelations(): List<MeishiRelation> {
        val list = mutableListOf<MeishiRelation>()
        val db = readableDatabase
        val cursor = db.query(TABLE_RELATIONS, null, null, null, null, null, null)
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    MeishiRelation(
                        id = it.getLong(it.getColumnIndexOrThrow(COL_REL_ID)),
                        fromMeishiId = it.getLong(it.getColumnIndexOrThrow(COL_REL_FROM_ID)),
                        toMeishiId = it.getLong(it.getColumnIndexOrThrow(COL_REL_TO_ID)),
                        relationType = it.getString(it.getColumnIndexOrThrow(COL_REL_TYPE)) ?: "",
                        createdAt = it.getString(it.getColumnIndexOrThrow(COL_REL_CREATED_AT)) ?: ""
                    )
                )
            }
        }
        return list
    }
}
