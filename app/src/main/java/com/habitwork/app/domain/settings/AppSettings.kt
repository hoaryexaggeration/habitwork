package com.habitwork.app.domain.settings

/** User choice for motion. [FOLLOW_SYSTEM] uses the phone animator setting. */
enum class ReduceMotionMode { FOLLOW_SYSTEM, ALWAYS_REDUCE }

/** Local app preferences for feel and accessibility. */
data class AppSettings(
    val hapticsEnabled: Boolean = true,
    val reduceMotion: ReduceMotionMode = ReduceMotionMode.FOLLOW_SYSTEM,
)
