package com.github.korurg.configuration.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The Jackett instances the app knows about.
 *
 * One field, a list: the "current" instance is the first one, so a stale copy of the
 * same choice cannot disagree with it.
 *
 * [legacyInstance] is read from older configs, which stored the single current
 * instance under `remoteJackettInstance`. It is folded into [remoteJackettInstances]
 * when the file is loaded, and never written back; keeping the field is only about
 * not losing a configured server on upgrade.
 */
@Serializable
data class JackettConfig(
    val remoteJackettInstances: List<RemoteJackettInstance> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("remoteJackettInstance")
    val legacyInstance: RemoteJackettInstance? = null,
) {
    /** The instance a search uses: the first configured one. */
    val remoteJackettInstance: RemoteJackettInstance?
        get() = remoteJackettInstances.firstOrNull()

    /** Folds the pre-list field into the list. */
    fun normalized(): JackettConfig = if (remoteJackettInstances.isEmpty() && legacyInstance != null) {
        copy(remoteJackettInstances = listOf(legacyInstance), legacyInstance = null)
    } else if (legacyInstance != null) {
        copy(legacyInstance = null)
    } else {
        this
    }
}
