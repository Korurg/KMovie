package com.github.korurg.feature.audio.ui

import com.github.korurg.feature.audio.domain.AudioOption

/**
 * A dubbing choice waiting on the user.
 *
 * The screen that started playback suspended on the pick ([AudioPicker.pick]);
 * the dialog answers it through [onDone] and the screen plays the answer.
 */
data class PendingAudio(
    /** Options. */
    val options: List<AudioOption>,
    val onDone: (AudioOption?) -> Unit,
)
