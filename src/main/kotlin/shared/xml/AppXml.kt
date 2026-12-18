package com.github.korurg.shared.xml

import kotlinx.serialization.modules.EmptySerializersModule
import nl.adaptivity.xmlutil.serialization.XML

/** The XML serializer configuration for external service responses. */
object AppXml {
    /** XML format for external service responses. */
    val format = XML(EmptySerializersModule()) {
        // The pure Kotlin parser does not resolve external entities and matches the safe
        // handling used for JSON in AppJson.
        defaultToGenericParser = true
        defaultPolicy {
            ignoreUnknownChildren()
        }
    }
}
