package com.railtime.app.core.logging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Instant
import java.time.ZoneId

class JsonLogFileStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `writes files, orders newest first, and rotates beyond maxFiles`() {
        val dir = tempFolder.newFolder("logs")
        val store = JsonLogFileStore(dir, maxFiles = 2, zoneId = ZoneId.of("Asia/Taipei"))

        val f1 = store.write("A", "{\"seq\":1}", Instant.parse("2026-12-25T01:00:00Z"))
        val f2 = store.write("B", "{\"seq\":2}", Instant.parse("2026-12-25T02:00:00Z"))
        val f3 = store.write("C", "{\"seq\":3}", Instant.parse("2026-12-25T03:00:00Z"))

        val files = store.listFilesNewestFirst()
        assertEquals(2, files.size)
        assertEquals(f3.name, files[0].name)
        assertEquals(f2.name, files[1].name)
        assertFalse(f1.exists())
    }

    @Test
    fun `guards against path traversal on read and delete`() {
        val dir = tempFolder.newFolder("safe_logs")
        val store = JsonLogFileStore(dir, maxFiles = 10)
        assertNull(store.readFullText("../secret.json"))
        assertFalse(store.delete("../secret.json"))
        assertTrue(store.listFilesNewestFirst().isEmpty())
    }
}
