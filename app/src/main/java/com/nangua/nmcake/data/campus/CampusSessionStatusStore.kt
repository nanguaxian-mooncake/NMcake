package com.nangua.nmcake.data.campus

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import com.nangua.nmcake.domain.campus.CampusCrypto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File

data class CampusSessionExpiredState(
    val packId: String,
    val credentialHash: String,
    val failedAt: Long,
) {
    fun matches(packId: String, credentials: Map<String, String>): Boolean =
        this.packId == packId && credentialHash == CampusSessionStatusStore.fingerprint(credentials)
}

/**
 * Persisted "school session expired" marker for the active campus pack. Bound to the current
 * credential fingerprint, so saving new credentials or switching schools ignores stale state.
 * Stays local: `filesDir/campus/` is excluded from cloud backup and `.sleepdown` backups.
 */
object CampusSessionStatusStore {
    private const val FileName = "session_status.json"
    private const val LogTag = "CampusSessionStatus"
    private val lock = Any()
    private val state = MutableStateFlow<CampusSessionExpiredState?>(null)
    private var initialized = false

    fun observe(context: Context): StateFlow<CampusSessionExpiredState?> {
        ensureLoaded(context)
        return state.asStateFlow()
    }

    fun current(context: Context): CampusSessionExpiredState? {
        ensureLoaded(context)
        return state.value
    }

    fun isExpired(context: Context, packId: String, credentials: Map<String, String>): Boolean =
        current(context)?.matches(packId, credentials) == true

    fun markExpired(context: Context, packId: String, credentials: Map<String, String>) {
        val app = context.applicationContext
        val hash = fingerprint(credentials)
        synchronized(lock) {
            ensureLoaded(app)
            val current = state.value
            if (current != null && current.packId == packId && current.credentialHash == hash) return
            val next = CampusSessionExpiredState(packId, hash, System.currentTimeMillis())
            state.value = next
            persist(app, next)
        }
    }

    fun markValid(context: Context, packId: String, credentials: Map<String, String>) {
        val app = context.applicationContext
        val hash = fingerprint(credentials)
        synchronized(lock) {
            ensureLoaded(app)
            val current = state.value ?: return
            if (current.packId == packId && current.credentialHash == hash) {
                state.value = null
                persist(app, null)
            }
        }
    }

    fun clear(context: Context) {
        val app = context.applicationContext
        synchronized(lock) {
            ensureLoaded(app)
            if (state.value == null) return
            state.value = null
            persist(app, null)
        }
    }

    internal fun fingerprint(credentials: Map<String, String>): String {
        val canonical = credentials.toSortedMap().entries
            .joinToString("\u0000") { "${it.key}=${it.value}" }
        return CampusCrypto.md5Hex(canonical.toByteArray(Charsets.UTF_8))
    }

    private fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(lock) {
            if (initialized) return
            val file = file(context)
            val text = if (file.isFile) {
                runCatching { AtomicFile(file).readFully().toString(Charsets.UTF_8) }.getOrNull()
            } else null
            state.value = text?.let { raw ->
                runCatching {
                    val obj = JSONObject(raw)
                    val packId = obj.optString("packId").takeIf(String::isNotBlank) ?: return@runCatching null
                    val hash = obj.optString("credentialHash").takeIf(String::isNotBlank) ?: return@runCatching null
                    CampusSessionExpiredState(packId, hash, obj.optLong("failedAt", 0L))
                }.getOrNull()
            }
            initialized = true
        }
    }

    private fun persist(context: Context, value: CampusSessionExpiredState?) {
        val file = file(context)
        runCatching {
            if (value == null) {
                if (file.exists()) file.delete()
                return@runCatching
            }
            val payload = JSONObject()
                .put("packId", value.packId)
                .put("credentialHash", value.credentialHash)
                .put("failedAt", value.failedAt)
                .toString()
            file.parentFile?.mkdirs()
            val atomic = AtomicFile(file)
            val stream = atomic.startWrite()
            try {
                stream.write(payload.toByteArray(Charsets.UTF_8))
                atomic.finishWrite(stream)
            } catch (error: Exception) {
                atomic.failWrite(stream)
                throw error
            }
        }.onFailure { Log.w(LogTag, "persist failed: ${it.javaClass.simpleName}") }
    }

    private fun file(context: Context): File = File(CampusCacheStore.rootDir(context), FileName)
}
