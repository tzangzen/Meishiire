package com.tzangzen.meishiire

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SmokeTest {

    @Test
    fun targetContext_hasDebugPackageName() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.tzangzen.meishiire.debug", appContext.packageName)
    }

    @Test
    fun databaseHelper_hasExpectedVersion() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        val dbHelper = MeishiDatabaseHelper(appContext)
        try {
            assertEquals(6, dbHelper.readableDatabase.version)
        } finally {
            dbHelper.close()
        }
    }
}
