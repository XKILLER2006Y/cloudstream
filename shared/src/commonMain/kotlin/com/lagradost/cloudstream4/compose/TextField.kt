package com.lagradost.cloudstream4.compose

import androidx.compose.foundation.border
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun BlackTextField(
    value: String,
    placeHolder : String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    onValueChange: (String) -> Unit,
) {
    TextField(
        modifier = modifier
            .focusOutline()
            .border(0.85.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.18f), RoundedShape()),
        value = value,
        onValueChange = onValueChange,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        placeholder = {
            Text(text = placeHolder)
        },
        singleLine = singleLine,
        shape = RoundedShape(),
        colors = Colors.blackTextField,
    )
}