package com.github.korurg.shared.speed

/** Minimum download speed budget, in megabits per second. */
const val MIN_DOWNLOAD_SPEED_MBPS: Int = 1

/** Maximum download speed budget, in megabits per second. */
const val MAX_DOWNLOAD_SPEED_MBPS: Int = 10_000

/** Default speed test target. */
const val DEFAULT_SPEED_TEST_URL: String = "https://speed.cloudflare.com/__down?bytes=50000000"
