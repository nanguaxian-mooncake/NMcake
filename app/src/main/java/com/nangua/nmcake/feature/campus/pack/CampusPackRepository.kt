package com.nangua.nmcake.feature.campus.pack

import android.content.Context
import android.util.AtomicFile
import com.nangua.nmcake.data.campus.CampusCacheStore
import com.nangua.nmcake.data.campus.CampusCredentialStore
import com.nangua.nmcake.domain.campus.CampusCapabilitySummary
import com.nangua.nmcake.domain.campus.CampusExtension
import com.nangua.nmcake.domain.campus.CampusExtensionSummary
import com.nangua.nmcake.domain.campus.CampusPack
import com.nangua.nmcake.domain.campus.CampusPackCatalogue
import com.nangua.nmcake.domain.campus.CampusPackParser
import com.nangua.nmcake.domain.campus.CampusPackSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit

/**
 * Repository for `edu-ai-dock/campus-packs` v2.
 * Packs shipped under `assets/campus_packs/` are always available offline and take precedence
 * over same-id entries in the online catalogue; other packs are downloaded on demand from
 * GitHub/Gitee with anti-hotlink handling, cached atomically under `filesDir/campus/`, and
 * [lastGoodBase] is kept in memory to avoid repeating timeouts.
 */
class CampusPackRepository(
    private val remotesOverride: List<String>? = null,
    private val bundledEnabled: Boolean = remotesOverride == null,
    private val downloader: (url: String, maxBytes: Long) -> ByteArray = ::downloadWithAntiHotlink,
) {
    companion object {
        const val GITHUB_BASE = "https://raw.githubusercontent.com/HaoZai000/edu-ai-dock/main/campus-packs"
        const val GITEE_BASE = "https://gitee.com/com_haooz_account/edu-ai-dock/raw/main/campus-packs"
        private const val CatalogueFileName = "index.json"
        private const val BundledPackDir = "campus_packs"
        private const val BundledExtensionDir = "campus_packs/extensions"
        private const val SharedSourcePrefs = "shiguang_warehouse_metadata"
        private const val SharedSourceKey = "repo_url"
        private const val CampusSourceKey = "campus_repo_source"
        private const val MaxDownloadBytes = 1L * 1024L * 1024L
        private val AutoUpdateIntervalMs = TimeUnit.DAYS.toMillis(7)

        val shared: CampusPackRepository by lazy { CampusPackRepository() }

        internal fun isNewerVersion(candidate: String, installed: String): Boolean {
            if (!CampusPackParser.isValidVersion(candidate)) return false
            if (!CampusPackParser.isValidVersion(installed)) return true
            val current = installed.split('.').map(String::toInt)
            val next = candidate.split('.').map(String::toInt)
            for (index in next.indices) {
                if (next[index] != current[index]) return next[index] > current[index]
            }
            return false
        }

        fun catalogueFile(context: Context): File =
            File(CampusCacheStore.rootDir(context), CatalogueFileName)

        fun packFile(context: Context, id: String): File {
            require(CampusPackParser.isValidId(id)) { "功能包 id 不合法" }
            val root = File(CampusCacheStore.rootDir(context), "packs").apply { mkdirs() }
            val target = File(root, "$id.json")
            require(target.canonicalFile.toPath().startsWith(root.canonicalFile.toPath())) {
                "功能包路径越界：$id"
            }
            return target
        }

        private fun extensionFile(context: Context, id: String): File {
            require(CampusPackParser.isValidId(id))
            return File(CampusCacheStore.rootDir(context), "extensions/$id.json")
        }

        internal fun downloadWithAntiHotlink(url: String, maxBytes: Long): ByteArray {
            var currentUrl = url
            repeat(2) { attempt ->
                val bytes = httpGet(currentUrl, maxBytes)
                if (bytes.isEmpty()) throw IOException("功能包仓库响应为空")
                if (attempt == 0 && isGiteeAntiHotlinkPage(bytes)) {
                    currentUrl = extractGiteeSignedUrl(bytes)
                        ?: throw IOException("无法解析 Gitee 防盗链签名链接")
                    return@repeat
                }
                if (isLikelyHtmlErrorPage(bytes)) {
                    throw IOException("功能包仓库返回了无效 HTML 页面")
                }
                return bytes
            }
            throw IOException("Gitee 防盗链跳转次数过多")
        }

        internal fun isLikelyHtmlErrorPage(bytes: ByteArray): Boolean {
            if (bytes.isEmpty()) return false
            val head = bytes.copyOf(minOf(bytes.size, 512)).toString(Charsets.UTF_8).trimStart().lowercase()
            return head.startsWith("<!doctype html") || head.startsWith("<html")
        }

        internal fun isGiteeAntiHotlinkPage(bytes: ByteArray): Boolean {
            if (bytes.isEmpty() || bytes.size > 1024) return false
            val head = bytes.toString(Charsets.UTF_8).trimStart()
            return head.startsWith("<") && head.contains("raw.giteeusercontent.com")
        }

        internal fun extractGiteeSignedUrl(bytes: ByteArray): String? =
            Regex("href=\"([^\"]+)\"").find(bytes.toString(Charsets.UTF_8))
                ?.groupValues?.get(1)
                ?.replace("&amp;", "&")

        private fun httpGet(url: String, maxBytes: Long): ByteArray {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.useCaches = false
            connection.setRequestProperty("Cache-Control", "no-cache")
            connection.connectTimeout = 15_000
            connection.readTimeout = 25_000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "application/json, */*")
            connection.setRequestProperty("User-Agent", "NMcake-Schedule/CampusPacks")
            return try {
                val status = connection.responseCode
                if (status !in 200..299) throw IOException("功能包请求失败：HTTP $status")
                connection.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        total += read
                        if (total > maxBytes) throw IOException("功能包响应超过大小限制")
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                }
            } finally {
                connection.disconnect()
            }
        }
    }

    private val mutex = Mutex()

    @Volatile
    private var lastGoodBase: String? = null

    @Volatile
    private var debugPack: CampusPack? = null

    @Volatile
    private var bundledPackCache: Map<String, CampusPack>? = null

    @Volatile
    private var bundledExtensionCache: Map<String, String>? = null

    private fun bundledPacks(context: Context): Map<String, CampusPack> {
        if (!bundledEnabled) return emptyMap()
        bundledPackCache?.let { return it }
        val app = context.applicationContext
        val loaded = runCatching {
            app.assets.list(BundledPackDir).orEmpty()
                .filter { it.endsWith(".json") }
                .mapNotNull { name ->
                    val id = name.removeSuffix(".json")
                    if (!CampusPackParser.isValidId(id)) return@mapNotNull null
                    runCatching {
                        app.assets.open("$BundledPackDir/$name").bufferedReader().use {
                            CampusPackParser.parsePack(it.readText(), downloaded = true)
                        }
                    }.getOrNull()?.takeIf { it.id == id }
                }
                .associateBy { it.id }
        }.getOrDefault(emptyMap())
        bundledPackCache = loaded
        return loaded
    }

    private fun bundledExtensionText(context: Context, id: String): String? {
        if (!bundledEnabled) return null
        val cache = bundledExtensionCache ?: run {
            val app = context.applicationContext
            val loaded = runCatching {
                app.assets.list(BundledExtensionDir).orEmpty()
                    .filter { it.endsWith(".json") }
                    .mapNotNull { name ->
                        val extId = name.removeSuffix(".json")
                        if (!CampusPackParser.isValidId(extId)) return@mapNotNull null
                        runCatching {
                            app.assets.open("$BundledExtensionDir/$name").bufferedReader().use { it.readText() }
                        }.getOrNull()?.let { extId to it }
                    }
                    .toMap()
            }.getOrDefault(emptyMap())
            bundledExtensionCache = loaded
            loaded
        }
        return cache[id]
    }

    // Bundled extensions follow the same precedence as bundled standard packs.
    private fun bundledExtension(context: Context, pack: CampusPack): CampusExtension? {
        val text = bundledExtensionText(context, pack.id) ?: return null
        val owner = bundledPacks(context)[pack.id] ?: pack
        return runCatching { CampusPackParser.parseExtension(text, owner) }.getOrNull()
    }

    private fun bundledExtensionSummary(context: Context, pack: CampusPack): CampusExtensionSummary? {
        val extension = bundledExtension(context, pack) ?: return null
        return CampusExtensionSummary(
            version = extension.version,
            path = CampusPackParser.extensionPath(pack.id),
            capabilities = extension.services.map { it.id },
        )
    }

    private fun bundledSummaries(context: Context): List<CampusPackSummary> =
        bundledPacks(context).values
            .map { it.toSummary(bundledExtensionSummary(context, it)) }
            .sortedBy { it.id }

    private fun CampusPack.toSummary(extension: CampusExtensionSummary? = null) = CampusPackSummary(
        id = id,
        name = name,
        description = description,
        version = version,
        maintainer = maintainer,
        capabilities = capabilities.map { CampusCapabilitySummary(it.id, it.title) },
        path = CampusPackParser.expectedPath(id),
        category = category,
        extension = extension,
    )

    private fun mergeBundled(context: Context, catalogue: CampusPackCatalogue): CampusPackCatalogue {
        val bundled = bundledSummaries(context)
        if (bundled.isEmpty()) return catalogue
        val bundledIds = bundled.map { it.id }.toSet()
        return catalogue.copy(packs = bundled + catalogue.packs.filterNot { it.id in bundledIds })
    }

    private fun requireSummaryMatches(pack: CampusPack, summary: CampusPackSummary) {
        if (pack.id != summary.id) throw IOException("功能包 id 与目录索引不一致")
        if (pack.version != summary.version) throw IOException("功能包版本与目录索引不一致")
        if (pack.category != summary.category || (summary.capabilities.isNotEmpty() &&
                pack.capabilities.map { it.id }.toSet() != summary.capabilities.map { it.id }.toSet())
        ) throw IOException("功能包分类或能力与目录索引不一致")
    }

    private fun writeBundledPackLocked(context: Context, pack: CampusPack) {
        val text = context.assets.open("$BundledPackDir/${pack.id}.json")
            .bufferedReader().use { it.readText() }
        atomicWrite(packFile(context, pack.id), text.toByteArray(Charsets.UTF_8))
        bundledExtensionText(context, pack.id)?.let { extension ->
            if (bundledExtension(context, pack) != null) {
                atomicWrite(extensionFile(context, pack.id), extension.toByteArray(Charsets.UTF_8))
            }
        }
        if (debugPack?.id == pack.id) debugPack = null
        CampusCacheStore.updateMeta(context) { meta ->
            meta.copy(installedIds = meta.installedIds + pack.id)
        }
    }

    fun isDebugPack(id: String): Boolean = debugPack?.id == id

    fun loadDebugPack(json: String): CampusPack {
        val pack = CampusPackParser.parsePack(json)
        debugPack = pack
        return pack
    }

    fun isGithubPreferred(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(SharedSourcePrefs, Context.MODE_PRIVATE)
        val explicit = prefs.getString(CampusSourceKey, null)
        if (explicit != null) return explicit.equals("github", ignoreCase = true)
        return prefs.getString(SharedSourceKey, "").orEmpty().contains("github.com", ignoreCase = true)
    }

    fun setPreferredSource(context: Context, github: Boolean) {
        context.applicationContext
            .getSharedPreferences(SharedSourcePrefs, Context.MODE_PRIVATE)
            .edit()
            .putString(CampusSourceKey, if (github) "github" else "gitee")
            .apply()
        lastGoodBase = null
    }

    fun orderedRemotes(context: Context): List<String> {
        val preferred = remotesOverride ?: if (isGithubPreferred(context)) {
            listOf(GITHUB_BASE, GITEE_BASE)
        } else {
            listOf(GITEE_BASE, GITHUB_BASE)
        }
        val good = lastGoodBase ?: return preferred
        return listOf(good) + preferred.filter { it != good }
    }

    fun cachedCatalogue(context: Context): CampusPackCatalogue? {
        val file = catalogueFile(context)
        val online = if (file.isFile) runCatching {
            CampusPackParser.parseCatalogue(AtomicFile(file).readFully().toString(Charsets.UTF_8))
        }.getOrNull() else null
        if (online != null) return mergeBundled(context, online)
        val bundled = if (bundledEnabled) bundledSummaries(context) else emptyList()
        if (bundled.isEmpty()) return null
        return CampusPackCatalogue(CampusPackParser.PROTOCOL_VERSION, bundled)
    }

    fun catalogueNeedsRefresh(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (cachedCatalogue(context) == null) return true
        // Bundled packs work offline; only auto-refresh the upstream catalogue once one was cached.
        if (bundledEnabled && !catalogueFile(context).isFile) return false
        val last = CampusCacheStore.loadMeta(context).catalogueUpdatedAt
        return last <= 0L || nowMillis - last >= AutoUpdateIntervalMs
    }

    fun packCheckNeedsRefresh(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val last = CampusCacheStore.loadMeta(context).packCheckedAt
        return last <= 0L || nowMillis - last >= AutoUpdateIntervalMs
    }

    suspend fun refreshCatalogue(context: Context): CampusPackCatalogue = withContext(Dispatchers.IO) {
        mutex.withLock {
            val app = context.applicationContext
            var lastError: Throwable? = null
            for (base in orderedRemotes(app)) {
                val attempt = runCatching {
                    val bytes = downloader("$base/$CatalogueFileName", MaxDownloadBytes)
                    val catalogue = CampusPackParser.parseCatalogue(bytes.toString(Charsets.UTF_8), downloaded = true)
                    if (catalogue.packs.isEmpty()) throw IOException("功能包目录为空")
                    if (catalogue.packs.any { !CampusPackParser.isValidVersion(it.version) }) throw IOException("功能包版本号无效")
                    ensureActive()
                    atomicWrite(catalogueFile(app), bytes)
                    CampusCacheStore.updateMeta(app) { it.copy(catalogueUpdatedAt = System.currentTimeMillis()) }
                    lastGoodBase = base
                    mergeBundled(app, catalogue)
                }
                attempt.onFailure { if (it is CancellationException) throw it }
                attempt.getOrNull()?.let { catalogue ->
                    val active = activePack(app)
                    if (active != null) {
                        catalogue.packs.firstOrNull { it.id == active.id }?.let { summary ->
                            syncExtensionLocked(app, active, summary)
                        }
                    }
                    return@withLock catalogue
                }
                lastError = attempt.exceptionOrNull()
            }
            throw (lastError ?: IOException("功能包列表下载失败"))
        }
    }

    suspend fun downloadPack(context: Context, summary: CampusPackSummary): CampusPack = withContext(Dispatchers.IO) {
        mutex.withLock {
            val app = context.applicationContext
            require(CampusPackParser.isValidId(summary.id)) { "功能包 id 不合法" }
            require(CampusPackParser.isStandardPath(summary.id, summary.path)) { "功能包路径不合法" }
            require(CampusPackParser.isValidVersion(summary.version)) { "功能包版本号无效" }
            val installed = installedPack(app, summary.id)
            if (installed != null && isNewerVersion(installed.version, summary.version)) return@withLock installed
            val bundled = bundledPacks(app)[summary.id]
            if (bundled != null) {
                requireSummaryMatches(bundled, summary)
                writeBundledPackLocked(app, bundled)
                syncExtensionLocked(app, bundled, summary)
                return@withLock bundled
            }
            var lastError: Throwable? = null
            for (base in orderedRemotes(app)) {
                val attempt = runCatching {
                    val bytes = downloader("$base/${summary.path}", MaxDownloadBytes)
                    val pack = CampusPackParser.parsePack(bytes.toString(Charsets.UTF_8), downloaded = true)
                    requireSummaryMatches(pack, summary)
                    ensureActive()
                    atomicWrite(packFile(app, summary.id), bytes)
                    if (debugPack?.id == summary.id) debugPack = null
                    CampusCacheStore.updateMeta(app) { meta ->
                        meta.copy(installedIds = meta.installedIds + summary.id)
                    }
                    lastGoodBase = base
                    pack
                }
                attempt.onFailure { if (it is CancellationException) throw it }
                attempt.getOrNull()?.let { pack ->
                    syncExtensionLocked(app, pack, summary)
                    return@withLock pack
                }
                lastError = attempt.exceptionOrNull()
            }
            throw (lastError ?: IOException("功能包下载失败"))
        }
    }

    fun availableServices(context: Context, pack: CampusPack): CampusExtension? {
        val extension = installedExtension(context, pack)
        val legacy = CampusPackParser.legacyClassrooms(pack) ?: return extension
        if (extension?.classrooms != null) return extension
        return CampusExtension(extension?.version ?: pack.version, extension?.services.orEmpty() + legacy)
    }

    internal fun installedExtension(context: Context, pack: CampusPack): CampusExtension? {
        if (isDebugPack(pack.id)) return null
        val bundled = bundledExtension(context, pack)
        if (bundled != null) {
            val summary = cachedCatalogue(context)?.packs?.firstOrNull { it.id == pack.id }?.extension ?: return null
            val active = bundled.services.filter { it.id in summary.capabilities }
            return bundled.copy(services = active).takeIf { active.isNotEmpty() }
        }
        val catalogue = cachedCatalogue(context)
        if (catalogue != null) {
            val summary = catalogue.packs.firstOrNull { it.id == pack.id }?.extension ?: return null
            val cached = readExtension(context, pack) ?: return null
            val active = cached.services.filter { it.id in summary.capabilities }
            return cached.copy(services = active).takeIf { active.isNotEmpty() }
        }
        return readExtension(context, pack)
    }

    private fun readExtension(context: Context, pack: CampusPack): CampusExtension? {
        val file = extensionFile(context, pack.id)
        if (!file.isFile || file.length() > MaxDownloadBytes) return null
        return runCatching { CampusPackParser.parseExtension(file.readText(), pack) }.getOrNull()
    }

    suspend fun syncExtension(context: Context, pack: CampusPack, summary: CampusPackSummary) =
        withContext(Dispatchers.IO) {
            mutex.withLock { syncExtensionLocked(context.applicationContext, pack, summary) }
        }

    // Updates independently of the standard version. A bad mirror cannot replace the last good copy.
    private suspend fun syncExtensionLocked(context: Context, pack: CampusPack, summary: CampusPackSummary) {
        val extension = summary.extension ?: return
        if (isDebugPack(pack.id) || pack.id != summary.id || pack.version != summary.version ||
            extension.path != CampusPackParser.extensionPath(pack.id)
        ) return
        val bundledText = bundledExtensionText(context, pack.id)
        if (bundledText != null) {
            if (runCatching { CampusPackParser.parseExtension(bundledText, pack, extension) }.isSuccess) {
                atomicWrite(extensionFile(context, pack.id), bundledText.toByteArray(Charsets.UTF_8))
                return
            }
        }
        val cached = readExtension(context, pack)
        if (cached != null && !isNewerVersion(extension.version, cached.version)) return
        for (base in orderedRemotes(context)) {
            currentCoroutineContext().ensureActive()
            try {
                val bytes = downloader("$base/${extension.path}", MaxDownloadBytes)
                require(bytes.size <= MaxDownloadBytes)
                CampusPackParser.parseExtension(bytes.toString(Charsets.UTF_8), pack, extension)
                currentCoroutineContext().ensureActive()
                atomicWrite(extensionFile(context, pack.id), bytes)
                return
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // This service is optional. Continue to the other mirror, leaving the standard pack intact.
            }
        }
    }

    suspend fun updateInstalledPack(context: Context, pack: CampusPack): CampusPack = withContext(Dispatchers.IO) {
        if (isDebugPack(pack.id)) return@withContext pack
        val app = context.applicationContext
        val bundled = bundledPacks(app)[pack.id]
        if (bundled != null) {
            mutex.withLock {
                writeBundledPackLocked(app, bundled)
                CampusCacheStore.updateMeta(app) { it.copy(packCheckedAt = System.currentTimeMillis()) }
            }
            return@withContext bundled
        }
        val current = installedPack(app, pack.id) ?: pack
        val catalogue = refreshCatalogue(app)
        val summary = catalogue.packs.firstOrNull { it.id == current.id }
        val latest = if (summary != null && isNewerVersion(summary.version, current.version)) {
            downloadPack(app, summary)
        } else {
            current
        }
        CampusCacheStore.updateMeta(app) { it.copy(packCheckedAt = System.currentTimeMillis()) }
        latest
    }

    fun installedIds(context: Context): Set<String> {
        val persisted = CampusCacheStore.loadMeta(context).installedIds
        val debugId = debugPack?.id ?: return persisted
        return persisted + debugId
    }

    fun selectedPackId(context: Context): String? {
        val selected = CampusCacheStore.loadMeta(context).selectedPackId ?: return null
        return selected.takeIf { it in installedIds(context) }
    }

    fun selectPack(context: Context, id: String) {
        if (!CampusPackParser.isValidId(id) || id !in installedIds(context)) return
        CampusCacheStore.updateMeta(context) {
            if (it.selectedPackId == id) it else it.copy(selectedPackId = id, capabilitySyncedAt = emptyMap())
        }
    }

    fun clearSelection(context: Context) {
        CampusCacheStore.updateMeta(context) { it.copy(selectedPackId = null) }
    }

    fun installedPack(context: Context, id: String): CampusPack? {
        debugPack?.takeIf { it.id == id }?.let { return it }
        if (id !in installedIds(context)) return null
        val file = packFile(context, id)
        val cached = if (file.isFile) runCatching {
            CampusPackParser.parsePack(AtomicFile(file).readFully().toString(Charsets.UTF_8))
        }.getOrNull() else null
        val bundled = bundledPacks(context)[id]
        if (bundled != null && (cached == null || isNewerVersion(bundled.version, cached.version))) return bundled
        return cached
    }

    fun installedPacks(context: Context): List<CampusPack> =
        installedIds(context).mapNotNull { installedPack(context, it) }

    fun activePack(context: Context): CampusPack? {
        val selectedId = selectedPackId(context) ?: return null
        return installedPack(context, selectedId)
    }

    /**
     * Signs out of the given pack by clearing its encrypted credentials, in-memory session,
     * and active selection while keeping the downloaded pack JSON cached locally.
     */
    fun signOut(context: Context, id: String) {
        val app = context.applicationContext
        CampusCredentialStore.clear(app, id)
        com.nangua.nmcake.data.campus.CampusSessionStatusStore.clear(app)
        com.nangua.nmcake.feature.campus.runtime.CampusSessionCache.shared.invalidatePack(id)
        CampusCacheStore.updateMeta(app) { meta ->
            meta.copy(selectedPackId = meta.selectedPackId?.takeUnless { it == id })
        }
    }

    fun uninstall(context: Context, id: String) {
        val app = context.applicationContext
        if (debugPack?.id == id) debugPack = null
        if (CampusPackParser.isValidId(id)) {
            packFile(app, id).delete()
            extensionFile(app, id).delete()
        }
        com.nangua.nmcake.feature.campus.runtime.CampusSessionCache.shared.invalidatePack(id)
        if (com.nangua.nmcake.data.campus.CampusSessionStatusStore.current(app)?.packId == id) {
            com.nangua.nmcake.data.campus.CampusSessionStatusStore.clear(app)
        }
        CampusCacheStore.updateMeta(app) { meta ->
            meta.copy(
                installedIds = meta.installedIds - id,
                selectedPackId = meta.selectedPackId?.takeUnless { it == id },
            )
        }
        CampusCredentialStore.clear(app, id)
    }

    private fun atomicWrite(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        try {
            tmp.outputStream().use { out ->
                out.write(bytes)
                out.fd.sync()
            }
            try {
                Files.move(
                    tmp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
    }
}
