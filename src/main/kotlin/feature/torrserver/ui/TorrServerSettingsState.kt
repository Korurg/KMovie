package com.github.korurg.feature.torrserver.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.TorrServerConfig
import com.github.korurg.feature.docker.exception.DockerCommandException
import com.github.korurg.feature.docker.exception.DockerUnavailableException
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.feature.torrserver.domain.torrServerRequiresContainerRecreate
import com.github.korurg.feature.torrserver.exception.TorrServerRequestException
import com.github.korurg.feature.torrserver.exception.TorrServerUnavailableException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

/** Hoisted state and actions of the TorrServer settings screen. */
internal class TorrServerSettingsState(
    private val configurationService: ConfigurationService,
    private val service: TorrServerService,
    private val scope: CoroutineScope,
) {
    private val saved: TorrServerConfig get() = configurationService.appConfig.torrServerConfig
    var draft by mutableStateOf(Draft.from(configurationService.appConfig.torrServerConfig))
    var warningOpen by mutableStateOf(false)
    var messageKey by mutableStateOf<String?>(null)
    var messageDetail by mutableStateOf<String?>(null)
    var applying by mutableStateOf(false)

    val parsed: ParsedDraft get() = ParsedDraft.of(draft, saved)
    val pending: TorrServerConfig? get() = parsed.config.takeIf { parsed.allValid && it != saved }

    // Image, port, folders and the manage flag live in the container, so changing
    // them recreates it. Cache, TTL and seeding go through REST without a restart.
    val pendingContainer: TorrServerConfig?
        get() = pending?.takeIf { torrServerRequiresContainerRecreate(saved, it) }
    val pendingLive: TorrServerConfig?
        get() = pending?.takeIf { !torrServerRequiresContainerRecreate(saved, it) }

    fun resolvePath(path: String): String = configurationService.paths.resolve(path)

    fun setManageContainer(value: Boolean) {
        draft = draft.copy(manageContainer = value)
        persist(saved.copy(manageContainer = value))
        scope.launch {
            runCatchingCancellable { service.ensureRunning() }
                .onFailure { error -> logApplyFailure(error, "torrserver: cannot apply the container setting") }
        }
    }

    fun setSeeding(value: Boolean) {
        if (value) {
            draft = draft.copy(seeding = true)
            persist(saved.copy(seedingEnabled = true))
            applyLive()
        } else {
            warningOpen = true
        }
    }

    fun disableSeeding() {
        warningOpen = false
        draft = draft.copy(seeding = false)
        persist(saved.copy(seedingEnabled = false))
        applyLive()
    }

    fun applyLive() {
        scope.launch { applyLiveResult(service.applyLiveSettings()) }
    }

    fun applyPending() {
        val next = pending ?: return
        val previous = saved
        persist(next)
        applying = true
        scope.launch {
            try {
                runCatchingCancellable {
                    if (torrServerRequiresContainerRecreate(previous, next)) {
                        applyRestartResult(service.restartContainer())
                    } else {
                        applyLiveResult(service.applyLiveSettings())
                    }
                }.onFailure { error ->
                    logApplyFailure(error, "torrserver: cannot apply the pending settings")
                    messageKey = "torrServerApplyFailed"
                    messageDetail = error.message
                }
            } finally {
                applying = false
            }
        }
    }

    private fun applyRestartResult(result: TorrServerState) {
        when (result) {
            is TorrServerState.Failed -> {
                logger.warn { "torrserver: container restart failed: ${result.messageKey}" }
                messageKey = result.messageKey
                messageDetail = result.detail
            }

            is TorrServerState.Running -> {
                logger.info { "torrserver: container restarted and settings applied" }
                messageKey = "torrServerApplied"
                messageDetail = null
            }

            else -> {
                messageKey = null
                messageDetail = null
            }
        }
    }

    private fun applyLiveResult(result: Result<Unit>) {
        result
            .onSuccess {
                logger.info { "torrserver: live settings applied" }
                messageKey = "torrServerLiveApplied"
                messageDetail = null
            }
            .onFailure { error ->
                logApplyFailure(error, "torrserver: cannot apply live settings")
                messageKey = "torrServerApplyFailed"
                messageDetail = error.message
            }
    }

    private fun logApplyFailure(error: Throwable, message: String) {
        if (error.isExpectedTorrServerUiFailure()) {
            logger.warn(error) { message }
        } else {
            logger.error(error) { message }
        }
    }

    private fun persist(next: TorrServerConfig) {
        configurationService.save(
            appConfig = configurationService.appConfig.copy(torrServerConfig = next),
        )
    }
}

private fun Throwable.isExpectedTorrServerUiFailure(): Boolean = this is DockerUnavailableException ||
    this is DockerCommandException ||
    this is TorrServerUnavailableException ||
    this is TorrServerRequestException
