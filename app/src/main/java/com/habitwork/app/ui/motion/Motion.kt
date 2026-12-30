package com.habitwork.app.ui.motion

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.habitwork.app.domain.settings.AppSettings
import com.habitwork.app.domain.settings.ReduceMotionMode

/** App settings for UI code. Provided at the app root; defaults are safe. */
val LocalAppSettings = compositionLocalOf { AppSettings() }

/** Shared motion tokens, so screens use the same timing and spring feel. */
object Motion {
    const val FastMillis = 120
    const val NormalMillis = 220
    const val SlowMillis = 360
    const val CelebrationMillis = 900

    fun <T> snappySpring(): SpringSpec<T> =
        spring(dampingRatio = 0.7f, stiffness = 1200f)

    fun <T> bouncySpring(): SpringSpec<T> =
        spring(dampingRatio = 0.35f, stiffness = 420f)

    fun <T> gentleSpring(): SpringSpec<T> =
        spring(dampingRatio = 1f, stiffness = 260f)

    fun <T> enterTween(): TweenSpec<T> =
        tween(durationMillis = NormalMillis, easing = FastOutSlowInEasing)

    fun <T> exitTween(): TweenSpec<T> =
        tween(durationMillis = FastMillis, easing = LinearOutSlowInEasing)

    fun <T> celebrationTween(): TweenSpec<T> =
        tween(durationMillis = CelebrationMillis, easing = FastOutSlowInEasing)
}

/**
 * Decision helper. Motion is reduced when the user chooses it in Settings,
 * or when the phone animator scale is off (0).
 */
fun shouldReduceMotion(mode: ReduceMotionMode, systemAnimatorScale: Float): Boolean =
    mode == ReduceMotionMode.ALWAYS_REDUCE || systemAnimatorScale <= 0f

/** Reads the phone animator duration scale. 0 means animations are off. */
fun systemAnimatorScale(context: Context): Float =
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    )

/** Current reduced-motion state: Settings override plus the phone animator scale. */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    var scale by remember { mutableStateOf(systemAnimatorScale(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scale = systemAnimatorScale(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return shouldReduceMotion(LocalAppSettings.current.reduceMotion, scale)
}
