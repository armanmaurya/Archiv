package com.armanmaurya.archiv.feature.viewer.core

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity

@Composable
fun WindowBrightnessEffect(
    manualBrightness: Float,
    isAutoBrightness: Boolean
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }

    DisposableEffect(manualBrightness, isAutoBrightness, activity) {
        val window = activity?.window
        val layoutParams = window?.attributes
        val originalBrightness = layoutParams?.screenBrightness ?: -1f

        layoutParams?.screenBrightness = if (isAutoBrightness) -1f else manualBrightness
        window?.attributes = layoutParams

        onDispose {
            layoutParams?.screenBrightness = originalBrightness
            window?.attributes = layoutParams
        }
    }
}

fun Context.findFragmentActivity(): FragmentActivity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is FragmentActivity) return current
        current = current.baseContext
    }
    return null
}
