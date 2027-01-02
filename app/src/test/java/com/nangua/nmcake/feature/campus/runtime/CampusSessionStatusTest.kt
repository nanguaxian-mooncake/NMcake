package com.nangua.nmcake.feature.campus.runtime

import android.app.Application
import com.nangua.nmcake.data.campus.CampusSessionStatusStore
import com.nangua.nmcake.domain.campus.CampusPackParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class CampusSessionStatusTest {
    private lateinit var server: MockWebServer

    @Before fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After fun tearDown() {
        server.shutdown()
        CampusSessionStatusStore.clear(RuntimeEnvironment.getApplication())
    }

    @Test fun cookiePackSessionExpiredExpressionMarksAndRecovers() = runBlocking {
        val baseUrl = server.url("").toString().trimEnd('/')
        val pack = CampusPackParser.parsePack(
            """
            {
              "protocol_version":2,"id":"cookie_session","version":"1.0.0",
              "fields":[{"key":"baseUrl","kind":"url","default":"https://portal.example.edu"},
                        {"key":"cookie","label":"Cookie","kind":"secret"}],
              "sessionExpired":"httpStatus == 401 || contains(body, 'login_slogin')",
              "capabilities":[{"kind":"records","id":"grades",
                "request":{"url":"baseUrl + '/grades'","headers":{"Cookie":"cookie"}},
                "rows":"body['rows']","rowTitle":"str(row['title'])","columns":[]}]
            }
            """.trimIndent()
        )
        val credentials = mapOf("baseUrl" to baseUrl, "cookie" to "sid=1")
        val events = mutableListOf<Boolean>()
        val runtime = CampusPackRuntime(onSessionState = { _, _, expired -> events += expired })

        server.enqueue(MockResponse().setBody("""<form id="yhm"></form> login_slogin"""))
        val error = runCatching {
            runtime.fetchRecords(pack, credentials, pack.recordsCapability("grades")!!)
        }.exceptionOrNull()
        assertTrue(error is CampusSessionExpiredException)
        assertEquals(listOf(true), events)

        server.enqueue(MockResponse().setBody("""{"rows":[{"title":"数学"}]}"""))
        val records = runtime.fetchRecords(pack, credentials, pack.recordsCapability("grades")!!)
        assertEquals("数学", records.single().title)
        assertEquals(listOf(true, false), events)
    }

    @Test fun expiredStateIsBoundToCurrentCredentials() {
        val context = RuntimeEnvironment.getApplication()
        val credentials = mapOf("cookie" to "sid=old")
        CampusSessionStatusStore.markExpired(context, "gdpi", credentials)
        assertTrue(CampusSessionStatusStore.isExpired(context, "gdpi", credentials))
        assertFalse(CampusSessionStatusStore.isExpired(context, "gdpi", mapOf("cookie" to "sid=new")))
        assertFalse(CampusSessionStatusStore.isExpired(context, "gziec", credentials))

        CampusSessionStatusStore.markValid(context, "gdpi", credentials)
        assertFalse(CampusSessionStatusStore.isExpired(context, "gdpi", credentials))
    }
}
