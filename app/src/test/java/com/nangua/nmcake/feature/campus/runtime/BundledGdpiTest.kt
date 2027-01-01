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
            val services = requireNotNull(repo.availableServices(context, pack))
            assertNotNull(services.classrooms)
            assertEquals(listOf("electricity", "water"), services.utilities.map { it.id })
            val electricity = services.query("electricity")
            assertEquals("living", electricity.auth.name)
            assertEquals(listOf("account", "customerCode"), electricity.auth.fields.map { it.key })
            assertEquals("18018", electricity.auth.fields.single { it.key == "customerCode" }.defaultValue)
            assertEquals(listOf("roomVerify", "roomName"), electricity.auth.independent?.prepare?.single()?.outputs?.map { it.first })
        } finally {
            repo.uninstall(context, "gdpi")
        }
    }

    @Test fun bundledGdpiUtilitiesParseModlistForElectricityAndWater() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = CampusPackRepository.shared
        val summary = requireNotNull(repo.cachedCatalogue(context)?.packs?.firstOrNull { it.id == "gdpi" })
        val pack = repo.downloadPack(context, summary)
        try {
            val services = requireNotNull(repo.availableServices(context, pack))
            val inner = """{"result":"0","roomfullname":"A栋101","roomverify":"rv-1","modlist":[""" +
                """{"accode":"51101","odd":"12.50","todayuse":"1.20","mac":"AA:BB","weekuselist":""" +
                """[{"daydate":"2026-12-31","weekday":"周四","dayuse":"1.20"}]},""" +
                """{"accode":"51201","odd":"3.20","todayuse":"0.10","mac":"DD:EE","weekuselist":[]}]}"""
            val outer = mapOf("code_" to 0L, "result_" to "true", "message_" to "获取成功！", "body" to inner)
            val engine = CampusExprEngine(pack.defs)
            for ((id, accode, balance, usage) in listOf(
                listOf("electricity", "51101", "12.50", "1.20"),
                listOf("water", "51201", "3.20", "0.10"),
            )) {
                val records = services.query(id).records
                val env = mapOf<String, Any?>("body" to outer, "roomVerify" to "rv-1", "roomName" to "A栋101")
                assertEquals(true, engine.eval(requireNotNull(records.check), env))
                val rows = engine.eval(records.rows, env) as List<*>
                assertEquals(1, rows.size)
                assertEquals(accode, (rows.single() as Map<*, *>)["accode"])
                val scope = env + ("row" to rows.single())
                assertEquals("A栋101", engine.eval(records.rowTitle, scope))
                val fields = records.columns.associate { it.key to engine.eval(it.expr, scope) }
                assertEquals(balance, fields["balance"])
                assertEquals(usage, fields["usage"])
                val unbound = mapOf("code_" to 0L, "result_" to "true", "message_" to "获取成功！",
                    "body" to """{"result":"-1","message":"未绑定房间"}""")
                assertEquals(false, engine.eval(requireNotNull(records.check), env + ("body" to unbound)))
            }
        } finally {
            repo.uninstall(context, "gdpi")
        }
    }

    @Test fun bundledGdpiTermCodesFollowAcademicTermAcrossNewYear() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = CampusPackRepository.shared
        val summary = requireNotNull(repo.cachedCatalogue(context)?.packs?.firstOrNull { it.id == "gdpi" })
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
