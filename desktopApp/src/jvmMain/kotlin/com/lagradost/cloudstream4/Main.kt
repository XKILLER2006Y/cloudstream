package com.lagradost.cloudstream4

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.lagradost.cloudstream4.compose.BlackButton
import com.lagradost.cloudstream4.compose.LiquidGlassCard
import com.lagradost.cloudstream4.compose.LocalFocusOutlineDefault
import com.lagradost.cloudstream4.compose.WhiteButton
import com.lagradost.cloudstream4.generated.resources.Res
import com.lagradost.cloudstream4.generated.resources.app_name
import com.lagradost.cloudstream4.generated.resources.default_icon
import com.lagradost.cloudstream4.generated.resources.preview
import com.lagradost.cloudstream4.theme.CloudStreamTheme
import com.lagradost.cloudstream4.theme.CloudStreamThemeMode
import com.lagradost.cloudstream4.theme.LocalHazeState
import com.lagradost.cloudstream4.theme.glassBackdropSource
import com.mihon.presentation.settings.widget.SwitchPreferenceWidget
import dev.chrisbanes.haze.rememberHazeState
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = stringResource(Res.string.app_name),
        icon = painterResource(Res.drawable.default_icon)
    ) {
        CloudStreamTheme(mode = CloudStreamThemeMode.Dark) {
            val hazeState = rememberHazeState()
            CompositionLocalProvider(
                LocalFocusOutlineDefault provides false,
                LocalHazeState provides hazeState,
            ) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) { paddingValues ->
                    Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .glassBackdropSource(hazeState)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            Color(0x4438BDF8),
                                            Color(0x220F172A),
                                            MaterialTheme.colorScheme.background,
                                        )
                                    )
                                )
                        )
                        Column(modifier = Modifier.padding(24.dp)) {
                            LiquidGlassCard {
                                Column {
                                    Text("CloudStream Desktop")
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row {
                                        WhiteButton("Hello in White") {}
                                        BlackButton("Hello in Black") {}
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            var checked by remember { mutableStateOf(false) }
                            SwitchPreferenceWidget(
                                title = "hello",
                                subtitle = "world",
                                icon = painterResource(Res.drawable.preview),
                                checked = checked,
                                onCheckedChanged = { checked = !checked }
                            )
                        }
                    }
                }
            }
        }
    }
}
