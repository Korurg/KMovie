package com.github.korurg.feature.jackett.ui

import androidx.compose.ui.geometry.Rect
import com.github.korurg.feature.jackett.domain.JackettConnectionUi

/** Callbacks of the Jackett settings connection list, grouped so stateless components stay small. */
internal interface JackettConnectionActions {
    /** Records the root bounds of a connection card for drag reordering. */
    fun onBounds(connectionId: String, bounds: Rect)

    /** Persists an edited connection. */
    fun onChanged(connection: JackettConnectionUi)

    /** Moves a connection one priority step up. */
    fun onMoveUp(connectionId: String)

    /** Moves a connection one priority step down. */
    fun onMoveDown(connectionId: String)

    /** Stops and removes a connection. */
    fun onRemove(connectionId: String)

    /** Checks a connection. */
    fun onCheck(connection: JackettConnectionUi)

    /** Starts dragging a connection. */
    fun onDragStart(connectionId: String)

    /** Moves the dragged connection under the pointer. */
    fun onDragTo(rootY: Float)

    /** Ends dragging a connection. */
    fun onDragEnd()

    /** Reloads a connection's indexer list. */
    fun onLoadIndexers(connectionId: String)
}
