package app.simple.launcher.ui

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.graphics.ColorUtils
import app.simple.launcher.config.ThemeConfig

/**
 * Makes the window follow the palette: its background (no white flash before the first drawing) and the clock, network and battery
 * icons of Android's own bar, dark on a light palette and light on a dark one. Android 15+ always draws our background behind that bar.
 */
fun ComponentActivity.applyWindowTheme(theme: ThemeConfig) {
    window.setBackgroundDrawable(ColorDrawable(theme.background))
    val bars = if (hasLightBackground(theme)) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) else SystemBarStyle.dark(Color.TRANSPARENT)
    enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
}

internal fun hasLightBackground(theme: ThemeConfig) = ColorUtils.calculateLuminance(theme.background) > 0.5
