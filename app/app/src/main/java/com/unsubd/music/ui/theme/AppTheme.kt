package com.unsubd.music.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * A full color palette: app UI, home-screen widget and floating player
 * all read from the same definition.
 *
 * [accent] is the "bone" role — icons, buttons, highlights.
 */
data class AppTheme(
    val id: String,
    val label: String,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val accent: Color,
    val text: Color,
    val subtle: Color,
    val faint: Color,
)

object Themes {

    /** The original olive #4F5330 + bone #EEE7D7. */
    val Olive = AppTheme(
        id = "olive", label = "Olive",
        bg = Color(0xFF11120A),
        surface = Color(0xFF4F5330),
        surface2 = Color(0xFF6C7048),
        accent = Color(0xFFEEE7D7),
        text = Color(0xFFFAF9F2),
        subtle = Color(0xFFCBCCB8),
        faint = Color(0xFF92947A),
    )

    val Midnight = AppTheme(
        id = "midnight", label = "Midnight",
        bg = Color(0xFF0A0F1E),
        surface = Color(0xFF1B2A4A),
        surface2 = Color(0xFF2C3E63),
        accent = Color(0xFF9FC1FF),
        text = Color(0xFFF2F6FF),
        subtle = Color(0xFFA9B8D8),
        faint = Color(0xFF6B7A99),
    )

    val Sunset = AppTheme(
        id = "sunset", label = "Sunset",
        bg = Color(0xFF1A100B),
        surface = Color(0xFF4A2A1B),
        surface2 = Color(0xFF6B3E27),
        accent = Color(0xFFFFB37C),
        text = Color(0xFFFFF6EF),
        subtle = Color(0xFFD8B4A0),
        faint = Color(0xFF997968),
    )

    val Forest = AppTheme(
        id = "forest", label = "Forest",
        bg = Color(0xFF0B1410),
        surface = Color(0xFF1E3D2B),
        surface2 = Color(0xFF2D5A40),
        accent = Color(0xFFA8E6B0),
        text = Color(0xFFF0FBF2),
        subtle = Color(0xFFA5C9AE),
        faint = Color(0xFF6E9078),
    )

    val Rose = AppTheme(
        id = "rose", label = "Rose",
        bg = Color(0xFF180B12),
        surface = Color(0xFF47202F),
        surface2 = Color(0xFF64314A),
        accent = Color(0xFFF5A8C0),
        text = Color(0xFFFFF3F7),
        subtle = Color(0xFFD3A6B5),
        faint = Color(0xFF8F6A77),
    )

    val Mono = AppTheme(
        id = "mono", label = "Mono",
        bg = Color(0xFF000000),
        surface = Color(0xFF1C1C1C),
        surface2 = Color(0xFF333333),
        accent = Color(0xFFFFFFFF),
        text = Color(0xFFFFFFFF),
        subtle = Color(0xFFB8B8B8),
        faint = Color(0xFF777777),
    )

    val list = listOf(Olive, Midnight, Sunset, Forest, Rose, Mono)

    fun byId(id: String?): AppTheme = list.firstOrNull { it.id == id } ?: Olive
}

/** Compose-observable current palette — assigning recomposes the whole app. */
object ThemeState {
    var current by mutableStateOf(Themes.Olive)
}

/** Persists the picked theme; readable from any process (widget / service). */
object ThemeStore {
    private const val PREFS = "unsubd_theme"
    private const val KEY_ID = "theme_id"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun get(context: Context): AppTheme = Themes.byId(prefs(context).getString(KEY_ID, null))

    /** Saves + updates the live Compose state. Widget/overlay refresh separately. */
    fun set(context: Context, theme: AppTheme) {
        prefs(context).edit().putString(KEY_ID, theme.id).apply()
        ThemeState.current = theme
        applyLauncherIcon(context, theme)
    }

    /**
     * Points the launcher at the alias whose icon matches [theme] — exactly
     * one of the manifest's Launcher* aliases is enabled at any time.
     */
    fun applyLauncherIcon(context: Context, theme: AppTheme) {
        val pm = context.packageManager
        Themes.list.forEach { t ->
            val suffix = t.id.replaceFirstChar { it.uppercase() }
            val cn = ComponentName(context, "com.unsubd.music.Launcher$suffix")
            pm.setComponentEnabledSetting(
                cn,
                if (t.id == theme.id)
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
