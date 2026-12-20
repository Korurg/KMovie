package com.github.korurg.shared.i18n

/** A typed user-facing message with its template arguments. */
data class UiMessage(
    /** Message key. */
    val key: MessageKey,
    /** Substitutions for the key's placeholders. */
    val arguments: List<Pair<String, Any?>> = emptyList(),
)
