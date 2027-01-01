package com.nangua.nmcake.feature.campus.runtime

import android.app.Application
import com.nangua.nmcake.domain.campus.CampusExpr
import com.nangua.nmcake.domain.campus.CampusExprEngine
import com.nangua.nmcake.feature.campus.pack.CampusPackRepository
import com.nangua.nmcake.feature.importing.ShiguangWarehouse
import com.nangua.nmcake.feature.importing.isBundledAdapter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BundledGziecTest {
    @Test fun bundledGziecPackIsListedAndInstallsOffline() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = CampusPackRepository.shared
        try {
            val summary = requireNotNull(repo.cachedCatalogue(context)?.packs?.firstOrNull { it.id == "gziec" })
            assertEquals("广州涉外经济职业技术学院", summary.name.resolve("zh-CN"))
            val pack = repo.downloadPack(context, summary)
            assertEquals("gziec", pack.id)
            assertNotNull(pack.login)
            assertNotNull(pack.timetableCapability())
            assertNotNull(pack.recordsCapability("grades"))
            assertNotNull(pack.recordsCapability("exams"))
            assertNotNull(pack.recordsCapability("credits"))
            assertEquals("gziec", repo.installedPack(context, "gziec")?.id)
            val services = requireNotNull(repo.availableServices(context, pack))
            assertNotNull(services.classrooms)
            assertEquals(listOf("electricity", "water"), services.utilities.map { it.id })
            val electricity = services.query("electricity")
            assertEquals("living", electricity.auth.name)
            assertEquals(listOf("account", "customerCode"), electricity.auth.fields.map { it.key })
            assertEquals("1235", electricity.auth.fields.single { it.key == "customerCode" }.defaultValue)
            assertEquals(listOf("roomVerify", "roomName"), electricity.auth.independent?.prepare?.single()?.outputs?.map { it.first })
        } finally {
            repo.uninstall(context, "gziec")
        }
    }

    @Test fun bundledGziecTermCodesFollowAcademicTermAcrossNewYear() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = CampusPackRepository.shared
        val summary = requireNotNull(repo.cachedCatalogue(context)?.packs?.firstOrNull { it.id == "gziec" })
        val pack = repo.downloadPack(context, summary)
        try {
            val january = CampusExprEngine(pack.defs, todayProvider = { LocalDate.of(2027, 1, 1) })
            assertEquals("2026", january.eval(CampusExpr.parse("xnmValue")))
            assertEquals("3", january.eval(CampusExpr.parse("xqmValue")))
            val february = CampusExprEngine(pack.defs, todayProvider = { LocalDate.of(2027, 2, 1) })
            assertEquals("2026", february.eval(CampusExpr.parse("xnmValue")))
            assertEquals("12", february.eval(CampusExpr.parse("xqmValue")))
            val august = CampusExprEngine(pack.defs, todayProvider = { LocalDate.of(2027, 8, 1) })
            assertEquals("2027", august.eval(CampusExpr.parse("xnmValue")))
            assertEquals("3", august.eval(CampusExpr.parse("xqmValue")))
        } finally {
            repo.uninstall(context, "gziec")
        }
    }

    @Test fun bundledGziecAdapterIsResolvedFromAssets() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val adapter = ShiguangWarehouse.loadAdapters(context)
            .single { it.school.id == "GZIEC" && it.adapterId == "GZIEC_01" }
        assertTrue(adapter.isBundledAdapter())
        assertTrue(ShiguangWarehouse.resolveScript(context, adapter).contains("jwsoft.gziec.edu.cn"))
    }

    @Test fun bundledGziecTimeSlotsPreferApiAndFallBackToSchoolSlots() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = CampusPackRepository.shared
        val summary = requireNotNull(repo.cachedCatalogue(context)?.packs?.firstOrNull { it.id == "gziec" })
        val pack = repo.downloadPack(context, summary)
        try {
            val timetable = requireNotNull(pack.timetableCapability())
            val timeSlots = requireNotNull(timetable.timeSlots)
            val engine = CampusExprEngine(pack.defs)
            val fallback = engine.eval(timeSlots, mapOf("timeSlotList" to emptyList<Any>())) as List<*>
            assertEquals(10, fallback.size)
            assertEquals("08:25", (fallback[0] as Map<*, *>)["start"])
            val api = listOf(mapOf("number" to 1L, "start" to "08:00", "end" to "08:45"))
            assertEquals(api, engine.eval(timeSlots, mapOf("timeSlotList" to api)))
        } finally {
            repo.uninstall(context, "gziec")
        }
    }

    @Test fun bundledGziecCreditsParsesLeafRequirements() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = CampusPackRepository.shared
        val summary = requireNotNull(repo.cachedCatalogue(context)?.packs?.firstOrNull { it.id == "gziec" })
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
            repo.uninstall(context, "gziec")
        }
    }

    private fun node(parent: String, id: String, req: String, done: String, title: String): String =
        "\"<li id='li$id' class='' fxfyqjd_id='$parent' xfyqzjdgx='' \" + getJdgx('') + \">\" + " +
            "\"<div class='title' data-content=''\" + \" xfyqjd_id='$id' jdkcsx='0' leaf='' sfmjd='0' >" +
            "<p class='title1' id='p$id' yxxf='$done' yqzdxf='$req' sftg='0'>\" + \"$title&nbsp;\" + " +
            "\$.i18n.get('yqxf') + \":...\" + \"</p></div></li>\""
}
