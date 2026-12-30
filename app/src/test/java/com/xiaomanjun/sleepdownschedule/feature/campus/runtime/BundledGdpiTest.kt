package com.xiaomanjun.sleepdownschedule.feature.campus.runtime

import android.app.Application
import com.xiaomanjun.sleepdownschedule.domain.campus.CampusExprEngine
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
            assertNotNull(pack.recordsCapability("credits"))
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

    @Test fun bundledGdpiCreditsParsesLeafRequirements() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = CampusPackRepository.shared
        val summary = requireNotNull(repo.cachedCatalogue(context)?.packs?.firstOrNull { it.id == "gdpi" })
        val pack = repo.downloadPack(context, summary)
        try {
            val credits = requireNotNull(pack.recordsCapability("credits"))
            val body = listOf(
                node("", "root", "138", "53.0", "主修"),
                node("root", "pub", "47", "31.0", "公共课"),
                node("pub", "pub_req", "47", "31.0", "公共必修课"),
                node("root", "major", "91", "22.0", "专业课"),
                node("major", "major_opt", "14", "2.0", "专业选修课"),
                node("", "root", "138", "53.0", "主修"),
            ).joinToString("")
            val engine = CampusExprEngine(pack.defs)
            val env = mapOf<String, Any?>("body" to body)
            assertEquals(true, engine.eval(requireNotNull(credits.check), env))
            val rows = engine.eval(credits.rows, env) as List<*>
            assertEquals(listOf("公共必修课", "专业选修课"), rows.map { (it as Map<*, *>)["title"] })
            assertEquals(listOf("47", "14"), rows.map { (it as Map<*, *>)["required"] })
            assertEquals(listOf("31.0", "2.0"), rows.map { (it as Map<*, *>)["done"] })
        } finally {
            repo.uninstall(context, "gdpi")
        }
    }

    private fun node(parent: String, id: String, req: String, done: String, title: String): String =
        "\"<li id='li$id' class='' fxfyqjd_id='$parent' xfyqzjdgx='' \" + getJdgx('') + \">\" + " +
            "\"<div class='title' data-content=''\" + \" xfyqjd_id='$id' jdkcsx='0' leaf='' sfmjd='0' >" +
            "<p class='title1' id='p$id' yxxf='$done' yqzdxf='$req' sftg='0'>\" + \"$title&nbsp;\" + " +
            "\$.i18n.get('yqxf') + \":...\" + \"</p></div></li>\""
}
