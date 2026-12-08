package com.phoneuse.app

import com.phoneuse.model.ActiveModelStatus
import com.phoneuse.model.AgentRole
import com.phoneuse.model.ModelClient
import com.phoneuse.model.ModelFallbackManager
import com.phoneuse.model.ModelHealthMonitor
import com.phoneuse.model.ModelOptions
import com.phoneuse.model.ModelRouter
import com.phoneuse.model.NimConnectionResult
import com.phoneuse.model.NimProbeReport
import com.phoneuse.model.NimRequestConfig
import com.phoneuse.model.NvidiaModelRegistry
import com.phoneuse.model.NvidiaNimClient
import com.phoneuse.model.OrchestratedModelClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

/**
 * Central NVIDIA NIM multi-agent coordinator holding the shared [NvidiaModelRegistry],
 * [ModelHealthMonitor], [ModelRouter], and [ModelFallbackManager].
 */
object NvidiaOrchestrator {
    val registry = NvidiaModelRegistry()
    val health = ModelHealthMonitor()
    val router = ModelRouter(registry, health)

    @Volatile
    private var maxRetries = 2

    val fallbackManager = ModelFallbackManager(health)
    private val catalogLock = Mutex()
    private var catalogKey: String? = null
    private var nextCatalogRefreshMs = 0L

    val activeStatus: StateFlow<ActiveModelStatus> get() = fallbackManager.activeStatus

    @Volatile
    var pointerEnabled: Boolean = true
        private set

    @Volatile
    var pointerLabels: Boolean = true
        private set

    suspend fun syncFromSettings(settings: SettingsStore) {
        maxRetries = settings.nvidiaMaxRetries.first()
        pointerEnabled = settings.nvidiaPointerEnabled.first()
        pointerLabels = settings.nvidiaPointerLabels.first()
        val overrides = settings.nvidiaRoleOverrides.first()
        registry.resetRoleAssignments()
        for ((roleName, pair) in overrides) {
            val role = AgentRole.entries.firstOrNull { it.name == roleName } ?: continue
            registry.setRoleAssignment(role, pair.first, pair.second)
        }
    }

    fun updatePointerConfig(enabled: Boolean, labels: Boolean) {
        pointerEnabled = enabled
        pointerLabels = labels
    }

    fun createClient(
        apiKey: String,
        options: ModelOptions,
        http: OkHttpClient,
        autoOrchestration: Boolean,
        requestConfig: NimRequestConfig,
    ): ModelClient {
        return OrchestratedModelClient(
            apiKey = apiKey,
            baseOptions = options,
            http = http,
            registry = registry,
            health = health,
            router = router,
            fallbackManager = fallbackManager,
            maxRetries = maxRetries,
            autoOrchestration = autoOrchestration,
            requestConfig = requestConfig,
        )
    }

    private fun selectCatalogAccount(apiKey: String) {
        val fingerprint = java.security.MessageDigest.getInstance("SHA-256")
            .digest(apiKey.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        if (fingerprint == catalogKey) return
        catalogKey = fingerprint
        nextCatalogRefreshMs = 0L
        registry.clearRuntimeState()
        health.reset()
    }

    suspend fun refreshCatalog(apiKey: String, http: OkHttpClient, force: Boolean = false): List<String> =
        catalogLock.withLock {
            selectCatalogAccount(apiKey)
            val now = android.os.SystemClock.elapsedRealtime()
            if (!force && now < nextCatalogRefreshMs) return@withLock registry.discoveredModels
            nextCatalogRefreshMs = now + 60_000L
            val listed = NvidiaNimClient.listModels(apiKey, http).filter(ModelProviders::chatCapable)
            registry.updateDiscoveredCatalog(listed)
            nextCatalogRefreshMs = now + 15 * 60_000L
            listed
        }

    suspend fun prepareCatalog(apiKey: String, http: OkHttpClient) {
        try {
            withTimeoutOrNull(4_000L) { refreshCatalog(apiKey, http) }
        } catch (_: com.phoneuse.model.ModelException) {
            // Settings exposes discovery errors. A configured NIM model can still serve requests.
        }
    }

    suspend fun testConnection(apiKey: String, http: OkHttpClient): NimConnectionResult = catalogLock.withLock {
        selectCatalogAccount(apiKey)
        health.resetAuthErrors()
        val result = NvidiaNimClient.testConnection(
            apiKey, http, fallbackProbeModel = registry.assignment(AgentRole.FAST).primaryModel,
            isChatModel = ModelProviders::chatCapable,
        )
        if (result.ok) {
            registry.updateDiscoveredCatalog(result.modelIds.filter(ModelProviders::chatCapable))
            nextCatalogRefreshMs = android.os.SystemClock.elapsedRealtime() + 15 * 60_000L
        }
        result
    }

    suspend fun discoverAndProbe(
        apiKey: String,
        http: OkHttpClient,
        probeDefaultRoles: Boolean = true,
    ): DiscoveryResult = withContext(Dispatchers.IO) {
        val listed = refreshCatalog(apiKey, http, force = true)
        val probeReports = mutableListOf<NimProbeReport>()
        if (probeDefaultRoles) {
            val enabled = registry.allAssignments().flatMap { listOf(it.primaryModel, it.backupModel) }
            val targets = (enabled.filter { listed.isEmpty() || it in listed } +
                listed.filter { registry.capability(it).supportsVision } + listed)
                .distinct().take(8)
            for (modelId in targets) {
                val cap = registry.capability(modelId)
                val report = NvidiaNimClient.probeModel(
                    apiKey = apiKey,
                    modelId = modelId,
                    http = http,
                    testTools = true,
                    testVision = cap.supportsVision && !cap.visionPinnedOff,
                    testStreaming = true,
                )
                registry.recordProbe(
                    modelId = modelId,
                    chatOk = report.chatOk,
                    toolsOk = report.toolsOk,
                    visionOk = report.visionOk,
                    streamingOk = report.streamingOk,
                    unsupportedParams = report.unsupportedParams,
                )
                health.markProbeResult(
                    modelId = modelId,
                    ok = report.chatOk,
                    error = report.error,
                    latencyMs = report.latencyMs,
                )
                probeReports += report
            }
        }
        DiscoveryResult(listedModels = listed, probes = probeReports)
    }

    fun reset() {
        nextCatalogRefreshMs = 0L
        registry.clearRuntimeState()
        health.reset()
    }

    data class DiscoveryResult(
        val listedModels: List<String>,
        val probes: List<NimProbeReport>,
    )
}
