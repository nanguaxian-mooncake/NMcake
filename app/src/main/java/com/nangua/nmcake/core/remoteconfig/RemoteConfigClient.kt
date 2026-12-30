package com.nangua.nmcake.core.remoteconfig

import com.nangua.nmcake.*

import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

internal sealed interface BootstrapFetchResult {
    data class Updated(val bootstrap: RemoteBootstrap, val etag: String?) : BootstrapFetchResult
    data object NotModified : BootstrapFetchResult
}

internal class RemoteConfigClient(
    private val apiBaseUrl: String = BuildConfig.SLEEPDOWN_API_BASE_URL,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true },
    private val allowed: () -> Boolean = { true }
) {
    private inline fun <T> request(
        connection: HttpURLConnection,
        send: () -> T
    ): T {
        connection.instanceFollowRedirects = false
        pending.add(connection)
        try {
            if (!allowed()) throw CancellationException("Consent withdrawn")
            return send()
        } finally {
            pending.remove(connection)
            connection.disconnect()
        }
    }

    fun fetchBootstrap(etag: String?): BootstrapFetchResult {
        val connection = (URL("$apiBaseUrl/api/v1/bootstrap").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            useCaches = false
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-SleepDown-Version-Code", BuildConfig.VERSION_CODE.toString())
            setRequestProperty("X-SleepDown-Version-Name", BuildConfig.VERSION_NAME)
            etag?.let { setRequestProperty("If-None-Match", it) }
        }
        return request(connection) {
            when (val status = connection.responseCode) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> BootstrapFetchResult.NotModified
                HttpURLConnection.HTTP_OK -> {
                    val encoded = connection.inputStream.use { it.readBytesLimited(MaxBootstrapBytes) }.toString(Charsets.UTF_8)
                    val bootstrap = json.decodeFromString<RemoteBootstrap>(encoded)
                    validateBootstrap(bootstrap)
                    BootstrapFetchResult.Updated(bootstrap, connection.getHeaderField("ETag"))
                }
                else -> error("Remote configuration request failed ($status)")
            }
        }
    }

    private fun validateBootstrap(bootstrap: RemoteBootstrap) {
        require(bootstrap.schemaVersion == 1) { "Unsupported bootstrap schema" }
        require(bootstrap.serverTime > 0) { "Invalid server time" }
    }

    private fun java.io.InputStream.readBytesLimited(limit: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8_192)
        var total = 0
        while (true) {
            val count = read(buffer)
            if (count < 0) break
            total += count
            require(total <= limit) { "Remote configuration response is too large" }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    companion object {
        private const val MaxBootstrapBytes = 512 * 1024
        private val pending = ConcurrentHashMap.newKeySet<HttpURLConnection>()

        fun activeRequests(): List<HttpURLConnection> = pending.toList()
    }
}
