package com.lagradost.cloudstream4.theme

import androidx.compose.ui.graphics.Color

enum class CloudStreamPrimaryColor(val color: Color) {
    NORMAL(Color(0xFF0A84FF)), // Apple System Blue
    BLUE(Color(0xFF0A84FF)),
    PURPLE(Color(0xFFBF5AF2)), // Apple System Purple
    GREEN(Color(0xFF30D158)), // Apple System Green
    GREEN_APPLE(Color(0xFF32D74B)),
    RED(Color(0xFFFF453A)),   // Apple System Red
    BANANA(Color(0xFFFFD60A)), // Apple System Yellow
    PARTY(Color(0xFFFF375F)),  // Apple System Pink / Coral
    PINK(Color(0xFFFF375F)),
    CARNATION_PINK(Color(0xFFFF2D55)),
    MAROON(Color(0xFF6B1D28)),
    DARK_GREEN(Color(0xFF1D5A34)),
    NAVY_BLUE(Color(0xFF0A4074)),
    GREY(Color(0xFF636366)),
    WHITE(Color(0xFFFFFFFF)),
    BROWN(Color(0xFF622C00)),
    ORANGE(Color(0xFFFF9F0A)), // Apple System Orange
    DANDELION_YELLOW(Color(0xFFFFD60A)),
    COOL_BLUE(Color(0xFF64D2FF)), // Apple System Cyan
    LAVENDER(Color(0xFFBF5AF2)),
    DYNAMIC(Color(0xFF0A84FF)),
    DYNAMIC_TWO(Color(0xFF64D2FF)),
}


internal object CloudStreamPalette {
    // Apple Liquid Glass Design System - Obsidian Glass & System Blue
    val Primary = Color(0xFF0A84FF)
    val PrimaryDark = Color(0xFF0071E3)
    val Ongoing = Color(0xFF64D2FF)

    val DarkPrimaryGrayBg = Color(0xFF121317) // Neutral Smoked Obsidian Container
    val DarkBlackBg = Color(0xFF08090C)       // Deep Neutral Cinema Obsidian Base
    val DarkIconGrayBg = Color(0xFF181A20)    // Neutral Elevated Surface
    val DarkBoxItemBg = Color(0xFF1A1C23)     // Neutral Card Surface
    val DarkText = Color(0xFFFFFFFF)           // Crisp High-Contrast Pure White
    val DarkGrayText = Color(0xFF98A2B3)       // Apple Secondary Label Slate
    val DarkIcon = Color(0xFF98A2B3)

    // Amoled
    val AmoledBlack = Color(0xFF000000)
    val AmoledNearBlack = Color(0xFF121212)

    // Light (Apple iOS 26 Porcelain Depth)
    val LightPrimaryGrayBg = Color(0xFFFFFFFF)
    val LightBlackBg = Color(0xFFECEEF3)
    val LightIconGrayBg = Color(0xFFE3E6EE)
    val LightBoxItemBg = Color(0xFFE3E6EE)
    val LightText = Color(0xFF0F1117)
    val LightGrayText = Color(0xFF5A6170)
    val LightIcon = Color(0xFF474E5C)

    // Dracula
    val DraculaPrimaryGrayBg = Color(0xFF414450)
    val DraculaBlackBg = Color(0xFF282A36)
    val DraculaIconGrayBg = Color(0xFF44475A)
    val DraculaBoxItemBg = Color(0xFF373844)
    val DraculaText = Color(0xFFF8F8F2)
    val DraculaGrayText = Color(0xFF6272A4)
    val DraculaIcon = Color(0xFF6272A4)

    // Lavender Dreams
    val LavenderPrimaryGrayBg = Color(0xFFF7EEFC)
    val LavenderBlackBg = Color(0xFFFDF0FB)
    val LavenderIconGrayBg = Color(0xFFB794F6)
    val LavenderBoxItemBg = Color(0xFFF8F5FF)
    val LavenderText = Color(0xFF2D1B47)
    val LavenderGrayText = Color(0xFF4A5880)
    val LavenderIcon = Color(0xFF7C3AED)

    // Silent Blue
    val SilentBluePrimaryGrayBg = Color(0xFF282F49)
    val SilentBlueBlackBg = Color(0xFF151A30)
    val SilentBlueIconGrayBg = Color(0xFF3A446A)
    val SilentBlueBoxItemBg = Color(0xFF3A446A)
    val SilentBlueText = Color(0xFFE0E1F3)
    val SilentBlueGrayText = Color(0xFF7B83B0)
    val SilentBlueIcon = Color(0xFF7B83B0)
}
