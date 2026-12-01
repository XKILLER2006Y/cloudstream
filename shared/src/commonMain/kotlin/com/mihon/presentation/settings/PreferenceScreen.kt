package com.mihon.presentation.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import com.lagradost.cloudstream4.theme.GlassSurfaceRole
import com.lagradost.cloudstream4.theme.LocalGlassEnabled
import com.lagradost.cloudstream4.theme.frostedGlassSurface
import com.mihon.presentation.settings.widget.PreferenceGroupHeader
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

/**
 * Preference Screen composable which contains a list of [Preference] items
 * @param items [Preference] items which should be displayed on the preference screen. An item can be a single [PreferenceItem] or a group ([Preference.PreferenceGroup])
 * @param modifier [Modifier] to be applied to the preferenceScreen layout
 */
@Composable
fun PreferenceScreen(
    items: List<Preference>,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val state = rememberLazyListState()
    val incomingHighlightKey = SearchableSettings.highlightKey
    var activeHighlightKey by remember { mutableStateOf(incomingHighlightKey) }
    LaunchedEffect(incomingHighlightKey) {
        if (incomingHighlightKey != null) {
            activeHighlightKey = incomingHighlightKey
            SearchableSettings.highlightKey = null
            val i = items.findHighlightedIndex(incomingHighlightKey)
            if (i >= 0) {
                delay(0.5.seconds)
                state.animateScrollToItem(i)
            }
            delay(3.seconds)
            activeHighlightKey = null
        }
    }

    LazyColumn(
        modifier = modifier,
        state = state,
        contentPadding = contentPadding,
    ) {
        items.fastForEachIndexed { i, preference ->
            when (preference) {
                // Create Preference Group
                is Preference.PreferenceGroup -> {
                    if (!preference.enabled) return@fastForEachIndexed

                    item {
                        if (LocalGlassEnabled.current) {
                            val visibleItems = preference.preferenceItems.filter { it.enabled }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                PreferenceGroupHeader(title = preference.title)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .frostedGlassSurface(
                                            role = GlassSurfaceRole.FrostedCard,
                                            shape = RoundedCornerShape(20.dp),
                                        )
                                ) {
                                    CompositionLocalProvider(
                                        LocalContentColor provides MaterialTheme.colorScheme.onSurface
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp)
                                        ) {
                                            visibleItems.forEachIndexed { idx, item ->
                                                PreferenceItem(
                                                    item = item,
                                                    highlightKey = activeHighlightKey,
                                                )
                                                if (idx < visibleItems.lastIndex && item !is Preference.PreferenceItem.CustomPreference) {
                                                    HorizontalDivider(
                                                        modifier = Modifier.padding(horizontal = 16.dp),
                                                        thickness = 0.5.dp,
                                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                PreferenceGroupHeader(title = preference.title)
                                preference.preferenceItems.forEach { item ->
                                    PreferenceItem(
                                        item = item,
                                        highlightKey = activeHighlightKey,
                                    )
                                }
                                if (i < items.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                                    )
                                }
                            }
                        }
                    }
                    item {
                        if (i < items.lastIndex) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }

                // Create Preference Item
                is Preference.PreferenceItem<*, *> -> item {
                    PreferenceItem(
                        item = preference,
                        highlightKey = activeHighlightKey,
                    )
                }
            }
        }
    }
}

private fun List<Preference>.findHighlightedIndex(highlightKey: String): Int {
    var lazyIndex = 0
    for (pref in this) {
        when (pref) {
            is Preference.PreferenceGroup -> {
                if (!pref.enabled) continue
                if (pref.preferenceItems.any { it.enabled && it.title == highlightKey }) {
                    return lazyIndex
                }
                lazyIndex += 2
            }
            is Preference.PreferenceItem<*, *> -> {
                if (pref.title == highlightKey) return lazyIndex
                lazyIndex += 1
            }
        }
    }
    return -1
}
