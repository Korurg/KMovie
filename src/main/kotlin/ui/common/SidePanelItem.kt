package com.github.korurg.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.Tooltip

/**
 * One item of a side panel: icon, optional label, the selected marker and a status dot.
 *
 * The main navigation and the settings navigation had two near-identical copies of
 * this drawing code, which had already drifted apart (the settings panel always shows
 * its labels). One component keeps the highlight, the tooltip and the indicator
 * consistent; [expanded] is what decides whether the label is shown.
 */
@Composable
fun SidePanelItem(
    imageVector: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    expanded: Boolean = true,
    /** Color of the status dot, e.g. "TorrServer is running". */
    indicator: Color? = null,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(6.dp)
    Tooltip(contentDescription) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .clip(shape)
                .background(if (selected) colors.surface else Color.Transparent)
                .drawBehind {
                    if (selected) {
                        drawRoundRect(
                            color = colors.primary,
                            topLeft = Offset(0f, 6.dp.toPx()),
                            size = Size(3.dp.toPx(), (size.height - 12.dp.toPx()).coerceAtLeast(0f)),
                            cornerRadius = CornerRadius(2.dp.toPx()),
                        )
                    }
                },
        ) {
            TextButton(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                shape = shape,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (selected) colors.primary else colors.onSurfaceVariant,
                ),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        Icon(imageVector = imageVector, contentDescription = contentDescription)
                        if (indicator != null) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .size(7.dp)
                                    .background(indicator, CircleShape),
                            )
                        }
                    }
                    if (expanded) {
                        Spacer(Modifier.width(8.dp))
                        Text(contentDescription, maxLines = 1)
                    }
                }
            }
        }
    }
}
