package com.lagradost.cloudstream4.compose

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.generated.resources.Res
import com.lagradost.cloudstream4.generated.resources.check
import org.jetbrains.compose.resources.painterResource

@Composable
fun WhiteFilterChip(
    selected: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    var hasFocus by remember { mutableStateOf(false) }
    val canHaveFocus = LocalFocusOutlineDefault.current
    FilterChip(
        shape = RoundedCornerShape(999.dp),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = if (hasFocus) {
                MaterialTheme.colorScheme.onBackground
            } else {
                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.22f)
            },
            disabledBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f),
            selectedBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f),
            disabledSelectedBorderColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        modifier = modifier.onFocusChanged { newFocus ->
            hasFocus = canHaveFocus && newFocus.hasFocus
        },
        selected = selected,
        enabled = enabled,
        colors = if (hasFocus) {
            Colors.whiteChipFocused
        } else {
            Colors.whiteChip
        },
        label = {
            Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        },
        leadingIcon = {
            AnimatedVisibility(selected || hasFocus) {
                Icon(
                    painter = painterResource(Res.drawable.check),
                    contentDescription = null
                )
            }
        },
        onClick = onClick
    )
}
