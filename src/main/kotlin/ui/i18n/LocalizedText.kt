package com.github.korurg.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.language.Language
import io.github.oshai.kotlinlogging.KotlinLogging
import java.util.Locale
import java.util.ResourceBundle

/** Local language. */
val LocalLanguage = compositionLocalOf { Language.EN }

private val logger = KotlinLogging.logger {}

@Composable
fun localizedText(key: String): String = rawText(key, LocalLanguage.current)

/** A typed message key: the same lookup, but the key cannot be a typo. */
@Composable
fun localizedText(key: MessageKey): String = rawText(key.key, LocalLanguage.current)

/**
 * A message with its `{placeholder}`s filled in.
 *
 * The templates carry their own placeholders (`{n}`, `{season}`, `{name}`), and a
 * forgotten `.replace` shows the literal braces on screen. Substitution happens here,
 * in one place, and a placeholder that is still present after substitution is logged:
 * it means the call and the template disagree, which no compiler catches.
 *
 * [args] are name/value pairs without braces: `localizedText("seasonNumber", "number" to 3)`.
 */
@Composable
fun localizedText(key: String, vararg args: Pair<String, Any?>): String =
    fill(rawText(key, LocalLanguage.current), args)

/** A typed message key with its placeholders. */
@Composable
fun localizedText(key: MessageKey, vararg args: Pair<String, Any?>): String =
    fill(rawText(key.key, LocalLanguage.current), args)

/** The bundle lookup without a composition, shared by both overloads. */
@Composable
private fun rawText(key: String, language: Language): String {
    val bundle = remember(language) {
        ResourceBundle.getBundle(
            "i18n.messages",
            Locale.forLanguageTag(language.localeTag),
            ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_DEFAULT),
        )
    }
    return if (bundle.containsKey(key)) {
        bundle.getString(key)
    } else {
        logger.error { "Localized text for key=$key not found" }
        "{$key}"
    }
}

/** Substitutes `{name}` for every pair; a leftover placeholder is a code bug. */
internal fun fill(template: String, args: Array<out Pair<String, Any?>>): String {
    var result = template
    args.forEach { (name, value) -> result = result.replace("{$name}", value?.toString().orEmpty()) }
    val leftover = PLACEHOLDER.find(result)?.value
    if (leftover != null) {
        logger.error { "Localized text still holds $leftover after substitution: $template" }
    }
    return result
}

private val PLACEHOLDER = Regex("""\{[A-Za-z0-9_]+}""")
