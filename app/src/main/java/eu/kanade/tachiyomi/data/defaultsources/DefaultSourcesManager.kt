package eu.kanade.tachiyomi.data.defaultsources

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.ui.ModePreferences
import eu.kanade.domain.ui.defaults.DefaultSourcesConfig
import eu.kanade.domain.ui.defaults.ManagedEntry
import eu.kanade.domain.ui.defaults.SourceHealth
import eu.kanade.domain.ui.defaults.planSetup
import eu.kanade.domain.ui.defaults.suggested
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.extension.manga.MangaExtensionManager
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.source.novel.LnReaderPluginStore
import eu.kanade.tachiyomi.source.novel.NovelStoreCatalog
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import logcat.LogPriority
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.tail.TLMR
import java.util.concurrent.ConcurrentHashMap

/**
 * Installs the suggested sources once, after onboarding, and keeps what it installed up to date.
 *
 * Nothing is installed unless [setupPending] is set, so a source removed later stays removed and users who
 * update the app get nothing new. Extensions go through the private installer (no system prompt), novel
 * plugins through the in-process [LnReaderPluginStore]. Anything already installed counts as present.
 */
@Inject
@SingleIn(AppScope::class)
class DefaultSourcesManager(
    private val context: Context,
    preferenceStore: PreferenceStore,
    private val network: eu.kanade.tachiyomi.network.NetworkHelper,
    private val mangaExtensions: MangaExtensionManager,
    private val animeExtensions: AnimeExtensionManager,
    private val novels: LnReaderPluginStore,
    private val modePreferences: ModePreferences,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val cachedConfig = preferenceStore.getString(Preference_CONFIG, "")
    private val lastFetch = preferenceStore.getLong(Preference_FETCHED, 0L)
    private val healthPref = preferenceStore.getString(Preference_HEALTH, "{}")
    private val managedPref = preferenceStore.getString(Preference_MANAGED, "")
    private val setupDone = preferenceStore.getStringSet(Preference_DONE, emptySet())
    private val setupPending = preferenceStore.getBoolean(Preference_PENDING, false)

    /** When an entry last failed, so that quick retries don't use up its attempts within minutes. */
    private val failedAt = ConcurrentHashMap<String, Long>()
    private var failureToastShown = false
    private var retries = 0

    private val health = SourceHealth(
        initial = runCatching { json.decodeFromString<Map<String, Int>>(healthPref.get()) }.getOrDefault(emptyMap()),
    )

    fun builtIn(): DefaultSourcesConfig = runCatching {
        val text = context.assets.open(ASSET).bufferedReader().use { it.readText() }
        DefaultSourcesConfig.parse(text, BuildConfig.VERSION_CODE.toLong())
    }.getOrNull() ?: DefaultSourcesConfig()

    fun config(): DefaultSourcesConfig {
        val cached = cachedConfig.get().takeIf { it.isNotBlank() }
            ?.let { DefaultSourcesConfig.parse(it, BuildConfig.VERSION_CODE.toLong()) }
        return DefaultSourcesConfig.choose(builtIn(), cached, null)
    }

    /** Downloads the remote config when the cached one is older than its ttl. A bad download keeps the old copy. */
    suspend fun refreshConfig(force: Boolean = false) {
        val ttlMs = config().ttlHours * 3_600_000L
        if (!force && System.currentTimeMillis() - lastFetch.get() < ttlMs) return
        runCatching {
            val text = network.client.newCall(GET(REMOTE_URL)).awaitSuccess().body.string()
            val parsed = DefaultSourcesConfig.parse(text, BuildConfig.VERSION_CODE.toLong())
            if (parsed != null) {
                cachedConfig.set(text)
                lastFetch.set(System.currentTimeMillis())
            }
        }.onFailure { logcat(LogPriority.WARN, it) { "default sources config fetch failed" } }
    }

    /** The end of onboarding: [install] is false when the user chose to add sources themselves. */
    fun finishOnboarding(install: Boolean) {
        setupPending.set(install)
        if (!install) return
        scope.launch {
            mutex.withLock {
                health.reset()
                saveHealth()
                setupDone.delete()
                failedAt.clear()
            }
            ensure()
        }
    }

    fun ensureAsync() {
        scope.launch { ensure() }
    }

    /** Works through a pending setup. Does nothing otherwise. */
    suspend fun ensure(): Unit = mutex.withLock {
        if (!setupPending.get()) return@withLock
        refreshConfig()
        val config = config()
        val visibility = modePreferences.visibility()
        val installed = installedPackages() + novels.pluginsFlow.value.map { it.id }
        val plan = {
            planSetup(true, config, visibility, health.dead()) { it.pkg in installed || it.pkg in setupDone.get() }!!
        }

        val missing = plan().toInstall
        var unreachable = false
        if (missing.isNotEmpty()) {
            logcat(LogPriority.INFO) { "default sources: installing ${missing.map { it.id }}" }
            refreshStores(missing)
            missing.filterNot { failedRecently(it.id) }.forEach { entry ->
                val ok = installEntry(entry)
                when (ok) {
                    // The store listing did not load (offline): not the source's fault
                    null -> unreachable = true

                    true -> health.success(entry.id)

                    false -> {
                        health.failure(entry.id)
                        failedAt[entry.id] = System.currentTimeMillis()
                    }
                }
            }
            saveHealth()
        }

        val left = plan()
        if (left.finished) {
            setupPending.set(false)
            retries = 0
            if (config.suggested(visibility).isNotEmpty()) {
                showToast(
                    if (left.givenUp.isEmpty()) {
                        TLMR.strings.default_sources_ready
                    } else {
                        TLMR.strings.default_sources_gave_up
                    },
                )
            }
            return@withLock
        }
        if (!failureToastShown) {
            failureToastShown = true
            showToast(TLMR.strings.default_sources_retry_later)
        }
        if (unreachable && retries < MAX_STORE_RETRIES) {
            retries++
            scope.launch {
                delay(20_000L * retries)
                ensure()
            }
        }
    }

    private fun failedRecently(id: String): Boolean =
        failedAt[id]?.let { System.currentTimeMillis() - it < FAILURE_SPACING_MS } == true

    private suspend fun showToast(message: dev.icerock.moko.resources.StringResource) {
        withUIContext { context.toast(message) }
    }

    /** Background job: retry a pending setup and update what the app installed itself. */
    suspend fun updateManaged() {
        val managed = managedPref.get().split(',').filter { it.isNotBlank() }.toSet()
        if (managed.isNotEmpty()) {
            runCatching { mangaExtensions.checkForUpdates() }
            runCatching { animeExtensions.checkForUpdates() }
            mangaExtensions.getLoadedExtensions()
                .filter { it.pkgName in managed }
                .forEach { ext -> runCatching { awaitInstall(mangaExtensions.updateExtension(ext)) } }
            animeExtensions.getLoadedExtensions()
                .filter { it.pkgName in managed }
                .forEach { ext -> runCatching { awaitInstall(animeExtensions.updateExtension(ext)) } }
            val url = LnReaderPluginStore.DEFAULT_REPO_URL
            novels.refreshCatalog(url)
            (novels.catalogsFlow.value[url] as? NovelStoreCatalog.Loaded)?.plugins?.forEach { item ->
                val have = novels.pluginsFlow.value.firstOrNull { it.id == item.id && it.id in managed }
                if (have != null && LnReaderPluginStore.isNewerVersion(item.version, have.version)) {
                    novels.installPlugin(item, url)
                }
            }
        }
        ensure()
    }

    private suspend fun installedPackages(): Set<String> =
        (
            mangaExtensions.getLoadedExtensions().map { it.pkgName } +
                animeExtensions.getLoadedExtensions().map { it.pkgName }
            ).toSet()

    private suspend fun refreshStores(missing: List<ManagedEntry>) {
        // findAvailableExtensions() is the call the Extensions screen makes; checkForUpdates() also refreshes the
        // stores' signing keys, which the installed extension is trusted by
        if (missing.any { it.kind == ManagedEntry.KIND_MANGA }) {
            runCatching { mangaExtensions.findAvailableExtensions() }
            runCatching { mangaExtensions.checkForUpdates() }
        }
        if (missing.any { it.kind == ManagedEntry.KIND_ANIME }) {
            runCatching { animeExtensions.findAvailableExtensions() }
            runCatching { animeExtensions.checkForUpdates() }
        }
        if (missing.any { it.kind == ManagedEntry.KIND_NOVEL }) {
            runCatching { novels.refreshCatalog(LnReaderPluginStore.DEFAULT_REPO_URL) }
        }
    }

    /**
     * The store listing once it contains [wanted], or whatever it holds after a while. The flow only starts
     * when it is collected, so reading its value without collecting would always see an empty list.
     */
    private suspend fun <T> listing(flow: Flow<List<T>>, wanted: (T) -> Boolean): List<T> =
        withTimeoutOrNull(LISTING_TIMEOUT_MS) { flow.first { it.any(wanted) } } ?: flow.first()

    /** True when installed, false when it failed or the listing lacks it, null when there is no listing. */
    private suspend fun installEntry(entry: ManagedEntry): Boolean? {
        val ok = runCatching {
            when (entry.kind) {
                ManagedEntry.KIND_MANGA -> {
                    val all = listing(mangaExtensions.availableExtensionsFlow) { it.pkgName == entry.pkg }
                    if (all.isEmpty()) return null
                    val ext = all.firstOrNull { it.pkgName == entry.pkg }
                    ext != null && awaitInstall(mangaExtensions.installPrivately(ext))
                }

                ManagedEntry.KIND_ANIME -> {
                    val all = listing(animeExtensions.availableExtensionsFlow) { it.pkgName == entry.pkg }
                    if (all.isEmpty()) return null
                    val ext = all.firstOrNull { it.pkgName == entry.pkg }
                    ext != null && awaitInstall(animeExtensions.installPrivately(ext))
                }

                else -> {
                    val url = LnReaderPluginStore.DEFAULT_REPO_URL
                    val catalog = novels.catalogsFlow.value[url] as? NovelStoreCatalog.Loaded ?: return null
                    val item = catalog.plugins.firstOrNull { it.id == entry.pkg }
                    item != null && novels.installPlugin(item, url).isSuccess
                }
            }
        }.onFailure {
            logcat(LogPriority.WARN, it) { "default source ${entry.id} failed to install" }
        }.getOrDefault(false)
        if (ok) {
            setupDone.set(setupDone.get() + entry.pkg)
            managedPref.set(
                (
                    managedPref.get().split(',').filter {
                        it.isNotBlank()
                    } + entry.pkg
                    ).distinct().joinToString(","),
            )
        }
        return ok
    }

    private suspend fun awaitInstall(steps: Flow<InstallStep>): Boolean =
        withTimeoutOrNull(INSTALL_TIMEOUT_MS) { steps.first { it.isCompleted() } } == InstallStep.Installed

    private fun saveHealth() {
        healthPref.set(json.encodeToString(health.snapshot()))
    }

    companion object {
        const val ASSET = "default-sources.json"
        const val REMOTE_URL =
            "https://raw.githubusercontent.com/addynoven/NeonHub/custom/config/default-sources.json"
        private const val MAX_STORE_RETRIES = 3
        private const val INSTALL_TIMEOUT_MS = 180_000L
        private const val LISTING_TIMEOUT_MS = 15_000L
        private const val FAILURE_SPACING_MS = 3_600_000L

        // Machine state, kept out of backups
        private val Preference_CONFIG = tachiyomi.core.common.preference.Preference.appStateKey(
            "default_sources_config",
        )
        private val Preference_FETCHED = tachiyomi.core.common.preference.Preference.appStateKey(
            "default_sources_fetched",
        )
        private val Preference_HEALTH = tachiyomi.core.common.preference.Preference.appStateKey(
            "default_sources_health",
        )
        private val Preference_MANAGED = tachiyomi.core.common.preference.Preference.appStateKey(
            "default_sources_managed",
        )
        private val Preference_DONE = tachiyomi.core.common.preference.Preference.appStateKey(
            "default_sources_setup_done",
        )
        private val Preference_PENDING =
            tachiyomi.core.common.preference.Preference.appStateKey("default_sources_setup_pending")
    }
}
