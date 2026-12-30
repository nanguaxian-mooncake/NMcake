package com.xiaomanjun.sleepdownschedule.feature.campus.runtime

import android.app.Application
import com.xiaomanjun.sleepdownschedule.feature.campus.pack.CampusPackRepository
import com.xiaomanjun.sleepdownschedule.feature.importing.ShiguangWarehouse
import com.xiaomanjun.sleepdownschedule.feature.importing.isBundledAdapter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BundledGdpiTest {
    @Test fun bundledGdpiPackIsListedAndInstallsOffline() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = CampusPackRepository.shared
        try {
            val summary = requireNotNull(repo.cachedCatalogue(context)?.packs?.firstOrNull { it.id == "gdpi" })
            assertEquals("广东理工职业学院", summary.name.resolve("zh-CN"))
            val pack = repo.downloadPack(context, summary)
            assertEquals("gdpi", pack.id)
            assertNotNull(pack.timetableCapability())
            assertNotNull(pack.recordsCapability("grades"))
            assertNotNull(pack.recordsCapability("exams"))
            assertEquals("gdpi", repo.installedPack(context, "gdpi")?.id)
        } finally {
            repo.uninstall(context, "gdpi")
        }
    }

    @Test fun bundledGdpiAdapterIsResolvedFromAssets() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val adapter = ShiguangWarehouse.loadAdapters(context)
            .single { it.school.id == "GDPI" && it.adapterId == "GDPI_01" }
        assertTrue(adapter.isBundledAdapter())
        assertTrue(ShiguangWarehouse.resolveScript(context, adapter).contains("jwgl.gdpi.edu.cn"))
    }
}
