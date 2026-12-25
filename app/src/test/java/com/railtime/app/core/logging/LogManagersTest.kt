package com.railtime.app.core.logging

import com.railtime.app.core.designsystem.theme.ThemePreference
import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.FareCabin
import com.railtime.app.domain.model.UserPreferences
import com.railtime.app.domain.model.log.ApiLogCategory
import com.railtime.app.domain.model.log.ApiLogRecord
import com.railtime.app.domain.model.log.SystemLogLevel
import com.railtime.app.domain.model.log.SystemLogSource
import com.railtime.app.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Instant
import java.time.ZoneId

class LogManagersTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val fakeClock = object : ClockProvider {
        override val zoneId: ZoneId = ZoneId.of("Asia/Taipei")
        override fun nowInstant(): Instant = Instant.parse("2026-12-25T10:00:00Z")
    }

    private class FakePrefsRepo : UserPreferencesRepository {
        private val flow = MutableStateFlow(UserPreferences())
        override val preferences: Flow<UserPreferences> = flow
        override suspend fun getCurrentPreferences(): UserPreferences = flow.value
        override suspend fun setThemePreference(theme: ThemePreference) = Unit
        override suspend fun setPreferredFareCabin(cabin: FareCabin) = Unit
        override suspend fun setShowNonStopStations(enabled: Boolean) = Unit
        override suspend fun setSystemLogEnabled(enabled: Boolean) = Unit
        override suspend fun setApiLogEnabled(enabled: Boolean) = Unit
    }

    @Test
    fun `ApiLogManager writes structured record, parses header snippet, and clears by category`() = runTest {
        val dir = tempFolder.newFolder("api_logs")
        val manager = ApiLogManager(dir, FakePrefsRepo(), fakeClock, maxFiles = 10)

        manager.writeSync(
            ApiLogRecord(
                category = ApiLogCategory.THSR.name,
                title = "高鐵時刻表 (台北 → 台南)",
                timestamp = "2026-12-25T18:00:00.123",
                method = "POST",
                url = "https://www.thsrc.com.tw/TimeTable/Search",
                status = 200,
                durationMs = 842,
                isSuccess = true,
                request = buildJsonObject { put("StartStation", "TaiPei") },
                response = buildJsonObject { put("success", true) }
            )
        )
        manager.writeSync(
            ApiLogRecord(
                category = ApiLogCategory.OTHER.name,
                title = "Health Check",
                timestamp = "2026-12-25T18:01:00.000",
                method = "GET",
                url = "https://example.com/health",
                status = 500,
                durationMs = 120,
                isSuccess = false
            )
        )

        val all = manager.logsFlow.value
        assertEquals(2, all.size)

        val thsrSummary = all.first { it.category == ApiLogCategory.THSR }
        assertEquals("高鐵時刻表 (台北 → 台南)", thsrSummary.title)
        assertEquals(200, thsrSummary.status)
        assertEquals(842L, thsrSummary.durationMs)
        assertTrue(thsrSummary.isSuccess)
        assertNotNull(manager.getRawJson(thsrSummary.id))

        manager.clearByCategory(ApiLogCategory.THSR)
        val remaining = manager.logsFlow.value
        assertEquals(1, remaining.size)
        assertEquals(ApiLogCategory.OTHER, remaining.first().category)
    }

    @Test
    fun `SystemLogManager persists and deletes notification entries`() = runTest {
        val dir = tempFolder.newFolder("sys_logs")
        val manager = SystemLogManager(dir, FakePrefsRepo(), fakeClock, maxFiles = 10)

        manager.writeSync(SystemLogLevel.SUCCESS, SystemLogSource.TOAST, "已加入常用路線")
        val entries = manager.logsFlow.value
        assertEquals(1, entries.size)
        assertEquals(SystemLogLevel.SUCCESS, entries.first().level)
        assertEquals(SystemLogSource.TOAST, entries.first().source)
        assertEquals("已加入常用路線", entries.first().message)

        manager.delete(entries.first().id)
        assertTrue(manager.logsFlow.value.isEmpty())
    }
}
