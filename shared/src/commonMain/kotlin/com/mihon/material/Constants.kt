package com.mihon.material

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp

class Padding {

    val extraLarge = 32.dp

    val large = 24.dp

    val medium = 16.dp

    val small = 8.dp

    val extraSmall = 4.dp
}

private val staticPadding = Padding()

val MaterialTheme.padding: Padding
    get() = staticPadding

val topSmallPaddingValues: PaddingValues
    get() = PaddingValues(top = 8.dp)

const val DISABLED_ALPHA = .38f
const val SECONDARY_ALPHA = .78f
