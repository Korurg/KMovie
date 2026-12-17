package com.github.korurg.feature.speedtest

import com.github.korurg.configuration.model.RecommendationConfig
import com.github.korurg.feature.speedtest.domain.SpeedTestPreset

/**
 * Known files large enough for a steady measurement.
 *
 * Public speed test endpoints are just as blockable as any other site, so the list is a
 * convenience and the address stays editable: a user can point at their ISP's file or
 * their own server. The first preset is the default.
 */
object SpeedTestPresets {
    /** All. */
    val all: List<SpeedTestPreset> = listOf(
        SpeedTestPreset(
            id = "cloudflare",
            titleKey = "speedPresetCloudflare",
            url = RecommendationConfig.DEFAULT_SPEED_TEST_URL,
        ),
        SpeedTestPreset(
            id = "ovh",
            titleKey = "speedPresetOvh",
            url = "https://proof.ovh.net/files/100Mb.dat",
        ),
        SpeedTestPreset(
            id = "hetzner",
            titleKey = "speedPresetHetzner",
            url = "https://speed.hetzner.de/100MB.bin",
        ),
        SpeedTestPreset(
            id = "tele2",
            titleKey = "speedPresetTele2",
            url = "http://speedtest.tele2.net/100MB.zip",
        ),
    )

    /** Default. */
    val default: SpeedTestPreset get() = all.first()

    fun presetFor(url: String): SpeedTestPreset? = all.firstOrNull { it.url.equals(url.trim(), ignoreCase = true) }
}
