package com.lagradost.cloudstream4.compose

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

object Colors {
    internal val blackButton
        @Composable @ReadOnlyComposable get() = ButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onBackground,
            disabledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            disabledContentColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
        )

    internal val whiteButton
        @Composable @ReadOnlyComposable get() = ButtonColors(
            containerColor = MaterialTheme.colorScheme.onBackground,
            contentColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContainerColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f),
            disabledContentColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
        )

    internal val whiteChip
        @Composable @ReadOnlyComposable get() = SelectableChipColors(
            containerColor = Color(0x331E293B),
            labelColor = Color(0xE6FFFFFF),
            leadingIconColor = Color(0xE6FFFFFF),
            trailingIconColor = Color(0xE6FFFFFF),

            disabledContainerColor = Color(0x1A1E293B),
            disabledSelectedContainerColor = Color(0x1A1E293B),
            disabledLabelColor = Color(0x80FFFFFF),
            disabledLeadingIconColor = Color(0x80FFFFFF),
            disabledTrailingIconColor = Color(0x80FFFFFF),

            selectedContainerColor = Color(0x592563EB),
            selectedLabelColor = Color.White,
            selectedLeadingIconColor = Color(0xFF60A5FA),
            selectedTrailingIconColor = Color(0xFF60A5FA),
        )
    internal val whiteChipFocused
        @Composable @ReadOnlyComposable get() = SelectableChipColors(
            containerColor = Color(0x4D3B82F6),
            labelColor = Color.White,
            leadingIconColor = Color.White,
            trailingIconColor = Color.White,

            disabledContainerColor = Color(0x1A1E293B),
            disabledSelectedContainerColor = Color(0x1A1E293B),
            disabledLabelColor = Color(0x80FFFFFF),
            disabledLeadingIconColor = Color(0x80FFFFFF),
            disabledTrailingIconColor = Color(0x80FFFFFF),

            selectedContainerColor = Color(0x802563EB),
            selectedLabelColor = Color.White,
            selectedLeadingIconColor = Color.White,
            selectedTrailingIconColor = Color.White,
        )
    internal val blackTextField @Composable get() = TextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onBackground,
        unfocusedTrailingIconColor = MaterialTheme.colorScheme.onBackground,
        focusedTrailingIconColor = MaterialTheme.colorScheme.onBackground,
        focusedLeadingIconColor = MaterialTheme.colorScheme.onBackground,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = MaterialTheme.colorScheme.onBackground,
    )
}