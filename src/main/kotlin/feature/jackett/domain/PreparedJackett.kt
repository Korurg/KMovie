package com.github.korurg.feature.jackett.domain

/** A ready-to-query Jackett endpoint: the base URL and the API key for the request. */
data class PreparedJackett(
    /** URL. */
    val url: String,
    /** API key. */
    val apiKey: String,
) {
    override fun toString(): String = "PreparedJackett(url=$url)"
}
