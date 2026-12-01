package com.lagradost.cloudstream3.ui.tutorial

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentManager
import com.lagradost.cloudstream3.CloudStreamApp
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream4.compose.focusOutline
import com.lagradost.cloudstream3.utils.BaseDialogComposeFragment
import com.lagradost.cloudstream4.compose.Screen

data class TutorialStep(
    val title: String,
    val subtitle: String,
    val badge: String,
    val iconRes: Int,
    val description: String,
    val highlights: List<String>
)

object TutorialData {
    val steps = listOf(
        TutorialStep(
            title = "Welcome to CloudStream",
            subtitle = "Your Ultimate Media Hub",
            badge = "100% Ad-Free • Open-Source",
            iconRes = R.drawable.baseline_help_outline_24,
            description = "CloudStream is a privacy-first, community-driven media aggregator. Unlike traditional apps, CloudStream does NOT host video files on central servers. Instead, it uses modular 'Extensions' (Providers) to scrape and stream media from the open web with zero ads and zero subscriptions.",
            highlights = listOf(
                "Total Freedom: You choose and control your media sources",
                "No Account Needed: Stream movies and shows immediately",
                "Universal Platform: Fully optimized for Touch, Mouse, and TV Remotes"
            )
        ),
        TutorialStep(
            title = "Extensions (Plugins)",
            subtitle = "The Engine Behind Your Content",
            badge = "CS-Repos Community Plugins Pre-Installed",
            iconRes = R.drawable.build_24px,
            description = "To watch movies, anime, and series, you need Extensions. Each extension knows how to scrape a specific media source.\n\nGreat News: We've pre-seeded the top community repositories from cs-repos (Phisher, MegaRepo, Aniyomi, CSX/Desi, French, Italian) by default, giving you dozens of top-tier streaming providers right out of the box!",
            highlights = listOf(
                "Download All: Tap the Download All icon inside any repository to install all providers in one click",
                "Multi-Select Delete: Easily select all or handpick providers to delete with full control",
                "Manage Anytime: Go to Settings -> Extensions to add new repositories or update plugins"
            )
        ),
        TutorialStep(
            title = "Home & Source Selector",
            subtitle = "Browse Movies, Series & Anime",
            badge = "Discover & Continue Watching",
            iconRes = R.drawable.home_icon_filled_24,
            description = "The Home screen showcases trending releases, bookmarks, and your Continue Watching queue so you never lose your spot.",
            highlights = listOf(
                "Source Switcher: Tap the source selector at the top of Home to switch between your installed extensions (e.g. Movies, Anime, Hindi)",
                "Random Recommendations: Tap 'Random' to get an instant movie or anime recommendation",
                "Rich Details: Tap any poster to see IMDb ratings, synopsis, cast, trailers, and full episode lists"
            )
        ),
        TutorialStep(
            title = "Universal Real-Time Search",
            subtitle = "Search All Sources in One Go",
            badge = "Simultaneous Multi-Source Scraping",
            iconRes = R.drawable.search_icon,
            description = "Never check websites one by one again. When you enter a title in the Search tab, CloudStream queries all of your installed extensions at the same time in real time.",
            highlights = listOf(
                "Category Filters: Filter instant results by Movie, Series, Anime, or Cartoon tabs",
                "Instant Redundancy: If a stream buffers or is slow, pick an alternative link from another provider in the search results",
                "Direct Search: Click a provider tag to search only that source"
            )
        ),
        TutorialStep(
            title = "Advanced Video Player",
            subtitle = "Effortless Controls on Phone & TV",
            badge = "Cinema-Grade Playback",
            iconRes = R.drawable.play_arrow_24px,
            description = "The built-in video player is packed with professional playback features and intuitive gestures:",
            highlights = listOf(
                "Swipe Controls: Swipe up/down on the left side for Brightness, right side for Volume",
                "Double-Tap Seeking: Double-tap left or right to skip backward or forward 10s",
                "Subtitles (CC): Auto-fetch subtitles online in English, Hindi, or any language, or load custom .srt files",
                "Audio & PiP: Switch dual-audio tracks, adjust playback speed, or minimize to Picture-in-Picture while using other apps"
            )
        ),
        TutorialStep(
            title = "Downloads & Offline Mode",
            subtitle = "Take Your Entertainment Anywhere",
            badge = "Zero Internet Needed",
            iconRes = R.drawable.arrow_circle_down_24px,
            description = "Traveling, commuting, or have slow Wi-Fi? Save full movies and entire TV seasons directly to your device storage.",
            highlights = listOf(
                "Quality Selection: Choose your preferred resolution (1080p, 720p, 480p) before downloading",
                "Batch Downloads: Queue multiple episodes or whole seasons at once",
                "Offline Vault: Access and watch all saved videos from the Downloads tab with zero internet connection"
            )
        ),
        TutorialStep(
            title = "Customization & Privacy",
            subtitle = "Tailor CloudStream to You",
            badge = "You Are in Full Control",
            iconRes = R.drawable.settings_icon_filled,
            description = "CloudStream is built for customization, freedom, and privacy:",
            highlights = listOf(
                "DNS over HTTPS (DoH): Enable in Settings -> General to bypass ISP blocks and speed throttling",
                "Anime & Movie Trackers: Connect AniList, MyAnimeList, or Simkl to sync your watch progress",
                "Backup & Restore: Export all bookmarks and settings to a file or Google Drive",
                "Reopen Anytime: You can view this complete tutorial guide anytime from Settings -> App Tutorial & Guide!"
            )
        )
    )
}

@Composable
fun AppTutorialScreen(
    onDismiss: () -> Unit
) {
    var currentStepIndex by remember { mutableIntStateOf(0) }
    val steps = TutorialData.steps
    val currentStep = steps[currentStepIndex]
    val isLastStep = currentStepIndex == steps.size - 1

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            color = Color.Transparent
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        // Top Bar: Step indicator + Skip button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = androidx.compose.foundation.BorderStroke(
                                    0.75.dp,
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.padding(vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Step ${currentStepIndex + 1} of ${steps.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }

                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.focusOutline()
                            ) {
                                Text(
                                    text = if (isLastStep) "Close" else "Skip",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Progress Bar
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (currentStepIndex + 1).toFloat() / steps.size },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = MaterialTheme.colorScheme.onSurface,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Animated Step Content
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                        ) {
                            AnimatedContent(
                                targetState = currentStepIndex,
                                transitionSpec = {
                                    val forward = targetState > initialState
                                    (slideInHorizontally { width -> if (forward) width / 4 else -width / 4 } + fadeIn())
                                        .togetherWith(slideOutHorizontally { width -> if (forward) -width / 4 else width / 4 } + fadeOut())
                                },
                                label = "TutorialStepAnimation"
                            ) { stepIndex ->
                                val step = steps[stepIndex]
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    // Step Icon in circular container
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(step.iconRes),
                                            contentDescription = null,
                                            modifier = Modifier.size(28.dp),
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Badge
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        border = androidx.compose.foundation.BorderStroke(
                                            0.75.dp,
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                                        )
                                    ) {
                                        Text(
                                            text = step.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Title
                                    Text(
                                        text = step.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )

                                    // Subtitle
                                    Text(
                                        text = step.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
                                    )

                                    // Description
                                    Text(
                                        text = step.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 22.sp,
                                        textAlign = TextAlign.Start,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // Highlights / Tips Box
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        border = androidx.compose.foundation.BorderStroke(
                                            0.75.dp,
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp)
                                        ) {
                                            Text(
                                                text = "PRO TIPS",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(bottom = 6.dp)
                                            )

                                            step.highlights.forEach { highlight ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 3.dp),
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Text(
                                                        text = "• ",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = highlight,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        lineHeight = 18.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Bottom Navigation Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (currentStepIndex > 0) {
                                OutlinedButton(
                                    onClick = { currentStepIndex-- },
                                    modifier = Modifier.focusOutline(),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "Previous",
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }

                            // Dot indicators
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                steps.indices.forEach { index ->
                                    val isSelected = index == currentStepIndex
                                    Box(
                                        modifier = Modifier
                                            .size(if (isSelected) 8.dp else 6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.onSurface
                                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
                                            )
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    if (isLastStep) {
                                        onDismiss()
                                    } else {
                                        currentStepIndex++
                                    }
                                },
                                modifier = Modifier.focusOutline(),
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.onSurface,
                                    contentColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Text(
                                    text = if (isLastStep) "Get Started" else "Next",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class AppTutorialDialogFragment : BaseDialogComposeFragment(), Screen {
    companion object {
        const val HAS_SEEN_APP_TUTORIAL_KEY = "has_seen_app_tutorial"

        fun show(fragmentManager: FragmentManager) {
            if (fragmentManager.isStateSaved) return
            val prev = fragmentManager.findFragmentByTag("AppTutorialDialog")
            if (prev != null) return
            val dialog = AppTutorialDialogFragment()
            dialog.show(fragmentManager, "AppTutorialDialog")
        }
    }

    @Composable
    override fun Content() {
        AppTutorialScreen(
            onDismiss = {
                CloudStreamApp.setKey(HAS_SEEN_APP_TUTORIAL_KEY, true)
                dismiss()
            }
        )
    }
}
