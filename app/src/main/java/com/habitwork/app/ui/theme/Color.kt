package com.habitwork.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * HabitWork is dark-only (owner decision D5). All app colors live in this
 * file as named tokens; screens must not define their own color literals.
 */
object HabitColors {
    val Primary = Color(0xFF8B6CFF)
    val OnPrimary = Color(0xFF160B3A)
    val PrimaryContainer = Color(0xFF312554)
    val OnPrimaryContainer = Color(0xFFE9DEFF)

    val Secondary = Color(0xFF2DD4BF)
    val OnSecondary = Color(0xFF052E2B)
    val SecondaryContainer = Color(0xFF113C39)
    val OnSecondaryContainer = Color(0xFFB8FFF4)

    val Tertiary = Color(0xFFFFB86B)
    val OnTertiary = Color(0xFF3A2200)
    val TertiaryContainer = Color(0xFF4A2E0B)
    val OnTertiaryContainer = Color(0xFFFFE0BD)

    val Background = Color(0xFF0B0E14)
    val OnBackground = Color(0xFFF0F1F5)
    val Surface = Color(0xFF11151D)
    val OnSurface = Color(0xFFF0F1F5)
    val SurfaceVariant = Color(0xFF1B2230)
    val OnSurfaceVariant = Color(0xFFA9B2C5)
    val Outline = Color(0xFF3A4457)
    val OutlineVariant = Color(0xFF293141)

    val Error = Color(0xFFFF7A85)
    val OnError = Color(0xFF3B0A0E)
    val ErrorContainer = Color(0xFF5C1B22)
    val OnErrorContainer = Color(0xFFFFDADB)

    val Warning = Color(0xFFFFC66D)

    val SurfaceBright = Color(0xFF2A3242)
    val SurfaceDim = Color(0xFF0B0E14)
    val SurfaceContainerLowest = Color(0xFF080B10)
    val SurfaceContainerLow = Color(0xFF10141B)
    val SurfaceContainer = Color(0xFF151A23)
    val SurfaceContainerHigh = Color(0xFF1B212C)
    val SurfaceContainerHighest = Color(0xFF232B38)
}

/** Shared accent palette for gradients, icons, badges and highlight cards. */
object HabitAccents {
    val Amber = Color(0xFFFFB703)
    val Orange = Color(0xFFFF7A1A)
    val Gold = Color(0xFFFF9F1C)
    val Yellow = Color(0xFFFFD166)
    val Pink = Color(0xFFFF5C8A)
    val Blue = Color(0xFF4D8BFF)
    val Cyan = Color(0xFF22D3EE)
    val Green = Color(0xFF22C55E)
    val Lime = Color(0xFFA3E635)
    val Purple = Color(0xFFA77BFF)
    val Red = Color(0xFFEF4444)

    /** Content color on accent-colored surfaces. */
    val OnAccent = Color.White

    /** Content color on light accent surfaces such as amber badges. */
    val OnLightAccent = Color(0xFF10131A)

    /** Dark icon/shadow color on light accent surfaces. */
    val Ink = Color.Black
}

/** Tinted dark panel backgrounds for screen headers and highlight cards. */
object HabitTints {
    val Violet = Color(0xFF1B1530)
    val Indigo = Color(0xFF1B2238)
    val Blue = Color(0xFF1B2A4A)
    val Forest = Color(0xFF1F3326)
    val Plum = Color(0xFF261733)
    val Aubergine = Color(0xFF2A1F3D)
    val Rose = Color(0xFF3A1F3D)
    val Midnight = Color(0xFF1E2A45)
    val HighlightStart = Color(0xFF3B2A6B)
    val HighlightEnd = Color(0xFF2A1F4D)
}

/** Reusable gradient pairs built from the accent and tint tokens. */
object HabitGradients {
    val HomeTab = listOf(HabitAccents.Amber, HabitAccents.Orange)
    val HabitsTab = listOf(HabitAccents.Green, HabitAccents.Lime)
    val PlanTab = listOf(HabitAccents.Blue, HabitAccents.Cyan)
    val FocusTab = listOf(HabitAccents.Purple, HabitAccents.Pink)
    val SocialTab = listOf(HabitAccents.Green, HabitAccents.Cyan)
    val BlueCyan = listOf(HabitAccents.Blue, HabitAccents.Cyan)
    val GoldYellow = listOf(HabitAccents.Gold, HabitAccents.Yellow)
    val GreenLime = listOf(HabitAccents.Green, HabitAccents.Lime)
    val HomeHighlight = listOf(HabitTints.HighlightStart, HabitTints.HighlightEnd)
}
