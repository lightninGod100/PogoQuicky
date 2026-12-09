package com.pogoquicky.app.data

import android.content.Context
import android.content.SharedPreferences
import com.pogoquicky.app.gesture.ThrowPath
import com.pogoquicky.app.gesture.ThrowPreset

class QuickyPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("pogo_quicky_prefs", Context.MODE_PRIVATE)

    var ballIconX: Float
        get() = prefs.getFloat(KEY_BALL_ICON_X, DEFAULT_BALL_ICON_X)
        set(value) = prefs.edit().putFloat(KEY_BALL_ICON_X, value.coerceIn(0.05f, 0.95f)).apply()

    var ballIconY: Float
        get() = prefs.getFloat(KEY_BALL_ICON_Y, DEFAULT_BALL_ICON_Y)
        set(value) = prefs.edit().putFloat(KEY_BALL_ICON_Y, value.coerceIn(0.05f, 0.97f)).apply()

    var ballStartX: Float
        get() = prefs.getFloat(KEY_BALL_START_X, DEFAULT_BALL_START_X)
        set(value) = prefs.edit().putFloat(KEY_BALL_START_X, value.coerceIn(0.1f, 0.9f)).apply()

    var ballStartY: Float
        get() = prefs.getFloat(KEY_BALL_START_Y, DEFAULT_BALL_START_Y)
        set(value) = prefs.edit().putFloat(KEY_BALL_START_Y, value.coerceIn(0.1f, 0.95f)).apply()

    var dismissX: Float
        get() = prefs.getFloat(KEY_DISMISS_X, DEFAULT_DISMISS_X)
        set(value) = prefs.edit().putFloat(KEY_DISMISS_X, value.coerceIn(0.05f, 0.95f)).apply()

    var dismissY: Float
        get() = prefs.getFloat(KEY_DISMISS_Y, DEFAULT_DISMISS_Y)
        set(value) = prefs.edit().putFloat(KEY_DISMISS_Y, value.coerceIn(0.1f, 0.9f)).apply()

    var runIconX: Float
        get() = prefs.getFloat(KEY_RUN_ICON_X, DEFAULT_RUN_ICON_X)
        set(value) = prefs.edit().putFloat(KEY_RUN_ICON_X, value.coerceIn(0.03f, 0.95f)).apply()

    var runIconY: Float
        get() = prefs.getFloat(KEY_RUN_ICON_Y, DEFAULT_RUN_ICON_Y)
        set(value) = prefs.edit().putFloat(KEY_RUN_ICON_Y, value.coerceIn(0.03f, 0.50f)).apply()

    var dockEnabled: Boolean
        get() = prefs.getBoolean(KEY_DOCK_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_DOCK_ENABLED, value).apply()

    var onlyInPogo: Boolean
        get() = prefs.getBoolean(KEY_ONLY_IN_POGO, false)
        set(value) = prefs.edit().putBoolean(KEY_ONLY_IN_POGO, value).apply()

    var autoDismissTray: Boolean
        get() = prefs.getBoolean(KEY_AUTO_DISMISS, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_DISMISS, value).apply()

    var autoRunAfterThrow: Boolean
        get() = prefs.getBoolean(KEY_AUTO_RUN, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_RUN, value).apply()

    var continuousAim: Boolean
        get() = prefs.getBoolean(KEY_CONTINUOUS_AIM, false)
        set(value) = prefs.edit().putBoolean(KEY_CONTINUOUS_AIM, value).apply()

    var humanize: Boolean
        get() = prefs.getBoolean(KEY_HUMANIZE, true)
        set(value) = prefs.edit().putBoolean(KEY_HUMANIZE, value).apply()

    var clockwiseSpin: Boolean
        get() = prefs.getBoolean(KEY_CLOCKWISE_SPIN, false)
        set(value) = prefs.edit().putBoolean(KEY_CLOCKWISE_SPIN, value).apply()

    var darkMode: Boolean
        get() = prefs.getBoolean(KEY_DARK_MODE, true)
        set(value) = prefs.edit().putBoolean(KEY_DARK_MODE, value).apply()

    var guideSeen: Boolean
        get() = prefs.getBoolean(KEY_GUIDE_SEEN, false)
        set(value) = prefs.edit().putBoolean(KEY_GUIDE_SEEN, value).apply()

    var onboardingSeen: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_SEEN, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_SEEN, value).apply()

    var guideExpanded: Boolean?
        get() = if (prefs.contains(KEY_GUIDE_EXPANDED)) prefs.getBoolean(KEY_GUIDE_EXPANDED, true) else null
        set(value) {
            if (value == null) prefs.edit().remove(KEY_GUIDE_EXPANDED).apply()
            else prefs.edit().putBoolean(KEY_GUIDE_EXPANDED, value).apply()
        }

    var presetCount: Int
        get() = prefs.getInt(KEY_PRESET_COUNT, ThrowPreset.DEFAULT_SLOTS)
            .coerceIn(ThrowPreset.MIN_SLOTS, ThrowPreset.MAX_SLOTS)
        set(value) = prefs.edit()
            .putInt(KEY_PRESET_COUNT, value.coerceIn(ThrowPreset.MIN_SLOTS, ThrowPreset.MAX_SLOTS))
            .apply()

    var dockPosX: Int
        get() = prefs.getInt(KEY_DOCK_X, -1)
        set(value) = prefs.edit().putInt(KEY_DOCK_X, value).apply()

    var dockPosY: Int
        get() = prefs.getInt(KEY_DOCK_Y, -1)
        set(value) = prefs.edit().putInt(KEY_DOCK_Y, value).apply()

    fun getCustomPreset(preset: ThrowPreset): ThrowPath? {
        val raw = prefs.getString("custom_preset_${preset.name}", null) ?: return null
        return ThrowPath.fromJson(raw)
    }

    fun setCustomPreset(preset: ThrowPreset, path: ThrowPath?) {
        val key = "custom_preset_${preset.name}"
        if (path == null) {
            prefs.edit().remove(key).apply()
        } else {
            prefs.edit().putString(key, path.toJson()).apply()
        }
    }

    fun hasCustomPreset(preset: ThrowPreset): Boolean =
        prefs.contains("custom_preset_${preset.name}")

    fun resetCalibrationAndPresets() {
        val editor = prefs.edit()
            .putFloat(KEY_BALL_ICON_X, DEFAULT_BALL_ICON_X)
            .putFloat(KEY_BALL_ICON_Y, DEFAULT_BALL_ICON_Y)
            .putFloat(KEY_BALL_START_X, DEFAULT_BALL_START_X)
            .putFloat(KEY_BALL_START_Y, DEFAULT_BALL_START_Y)
            .putFloat(KEY_DISMISS_X, DEFAULT_DISMISS_X)
            .putFloat(KEY_DISMISS_Y, DEFAULT_DISMISS_Y)
            .putFloat(KEY_RUN_ICON_X, DEFAULT_RUN_ICON_X)
            .putFloat(KEY_RUN_ICON_Y, DEFAULT_RUN_ICON_Y)
        for (preset in ThrowPreset.entries) {
            editor.remove("custom_preset_${preset.name}")
        }
        editor.apply()
    }

    companion object {
        // Defaults tuned to standard 20:9 Android Pokémon GO catch screen
        const val DEFAULT_BALL_ICON_X = 0.875f
        const val DEFAULT_BALL_ICON_Y = 0.902f
        const val DEFAULT_BALL_START_X = 0.50f
        const val DEFAULT_BALL_START_Y = 0.86f
        const val DEFAULT_DISMISS_X = 0.18f
        const val DEFAULT_DISMISS_Y = 0.48f
        const val DEFAULT_RUN_ICON_X = 0.105f
        const val DEFAULT_RUN_ICON_Y = 0.068f

        private const val KEY_BALL_ICON_X = "ball_icon_x"
        private const val KEY_BALL_ICON_Y = "ball_icon_y"
        private const val KEY_BALL_START_X = "ball_start_x"
        private const val KEY_BALL_START_Y = "ball_start_y"
        private const val KEY_DISMISS_X = "dismiss_x"
        private const val KEY_DISMISS_Y = "dismiss_y"
        private const val KEY_RUN_ICON_X = "run_icon_x"
        private const val KEY_RUN_ICON_Y = "run_icon_y"
        private const val KEY_DOCK_ENABLED = "dock_enabled"
        private const val KEY_ONLY_IN_POGO = "only_in_pogo"
        private const val KEY_AUTO_DISMISS = "auto_dismiss"
        private const val KEY_AUTO_RUN = "auto_run"
        private const val KEY_CONTINUOUS_AIM = "continuous_aim"
        private const val KEY_HUMANIZE = "humanize"
        private const val KEY_CLOCKWISE_SPIN = "clockwise_spin"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_GUIDE_SEEN = "guide_seen"
        private const val KEY_ONBOARDING_SEEN = "onboarding_seen"
        private const val KEY_GUIDE_EXPANDED = "guide_expanded"
        private const val KEY_PRESET_COUNT = "preset_count"
        private const val KEY_DOCK_X = "dock_x"
        private const val KEY_DOCK_Y = "dock_y"
    }
}
