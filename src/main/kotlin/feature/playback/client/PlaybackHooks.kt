package com.github.korurg.feature.playback.client

import com.github.korurg.feature.playback.domain.AudioSelectionPort
import com.github.korurg.feature.playback.domain.NoAudioSelection
import com.github.korurg.shared.playback.PlaybackRequest

/** Side-effect hooks the player uses without depending on title or episode models. */
class PlaybackHooks(
    /** Callback invoked on executable provider. */
    val executableProvider: () -> String,
    /** Audio. */
    val audio: AudioSelectionPort = NoAudioSelection,
    /** Command builder. */
    val commandBuilder: VlcCommandBuilder = VlcCommandBuilder(),
    /**
     * Resolves the episode a request plays, when the file name names one.
     *
     * The mapping already exists when the card started the playback: the episode list
     * was built from the same file list. Asking here keeps the player free of the
     * episode model, and a title with no mapping simply counts no episode.
     */
    val episodeResolver: suspend (PlaybackRequest) -> Long? = { null },
    /**
     * Resolves the title a request belongs to, when the card did not name one.
     *
     * The per-title dubbing preference is written through it, the same way the
     * episode mapping is read back: the player never talks to the title model.
     */
    val titleResolver: suspend (PlaybackRequest) -> Long? = { null },
    /** Collection status transitions driven by playback start and finish. */
    val status: PlaybackStatusHooks = PlaybackStatusHooks(),
)
