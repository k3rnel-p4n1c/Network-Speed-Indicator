package com.networkspeed.indicator.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class UnitType { BITS, BYTES }
enum class DisplayMode { BOTH_STACKED, DOWNLOAD_ONLY, UPLOAD_ONLY }
enum class StackedOrder { DOWNLOAD_TOP, UPLOAD_TOP }
enum class ArrowStyle(val down: String, val up: String) {
    SLIM("↓", "↑"),
    TRIANGLE("▼", "▲")
}
enum class ColorMode { AUTO, WHITE, BLACK, DYNAMIC_ACCENT }
enum class WeightOption(val cssWeight: Int) {
    NORMAL(400),
    MEDIUM(500),
    SEMIBOLD(600)
}

data class SpeedConfig(
    val isEnabled: Boolean = true,
    val unitType: UnitType = UnitType.BYTES,
    val useBinaryBase: Boolean = false,
    val compactUnit: Boolean = false,
    val displayMode: DisplayMode = DisplayMode.BOTH_STACKED,
    val stackedOrder: StackedOrder = StackedOrder.UPLOAD_TOP,
    val showArrows: Boolean = true,
    val arrowStyle: ArrowStyle = ArrowStyle.TRIANGLE,
    val colorMode: ColorMode = ColorMode.AUTO,
    val fontWeight: WeightOption = WeightOption.MEDIUM,
    val textSizeSp: Float = 8.5f,
    val autoAlignStatusBar: Boolean = true,
    val statusBarGapDp: Float = 6f,
    val rightOffsetDp: Float = 137f,
    val verticalOffsetDp: Float = 0f,
    val hideWhenIdle: Boolean = false,
    val hideWhenOffline: Boolean = true,
    val showOnLockscreen: Boolean = false,
    val updateIntervalMs: Long = 1000L
)

class SpeedPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(readConfig())
    val config: StateFlow<SpeedConfig> = _config.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _config.value = readConfig()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregister() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun update(transform: (SpeedConfig) -> SpeedConfig) {
        val next = transform(_config.value)
        writeConfig(next)
        _config.value = next
    }

    fun resetDefaults() {
        val defaults = SpeedConfig(isEnabled = _config.value.isEnabled)
        writeConfig(defaults)
        _config.value = defaults
    }

    private fun readConfig(): SpeedConfig {
        return SpeedConfig(
            isEnabled = prefs.getBoolean(KEY_ENABLED, true),
            unitType = enumValueOrDefault(prefs.getString(KEY_UNIT_TYPE, null), UnitType.BYTES),
            useBinaryBase = prefs.getBoolean(KEY_BINARY_BASE, false),
            compactUnit = prefs.getBoolean(KEY_COMPACT_UNIT, false),
            displayMode = enumValueOrDefault(prefs.getString(KEY_DISPLAY_MODE, null), DisplayMode.BOTH_STACKED),
            stackedOrder = enumValueOrDefault(prefs.getString(KEY_STACKED_ORDER, null), StackedOrder.UPLOAD_TOP),
            showArrows = prefs.getBoolean(KEY_SHOW_ARROWS, true),
            arrowStyle = enumValueOrDefault(prefs.getString(KEY_ARROW_STYLE, null), ArrowStyle.TRIANGLE),
            colorMode = enumValueOrDefault(prefs.getString(KEY_COLOR_MODE, null), ColorMode.AUTO),
            fontWeight = enumValueOrDefault(prefs.getString(KEY_FONT_WEIGHT, null), WeightOption.MEDIUM),
            textSizeSp = prefs.getFloat(KEY_TEXT_SIZE_SP, 8.5f).coerceIn(7.5f, 14.0f),
            autoAlignStatusBar = prefs.getBoolean(KEY_AUTO_ALIGN_SB, true),
            statusBarGapDp = prefs.getFloat(KEY_SB_GAP_DP, 6f).coerceIn(0f, 24f),
            rightOffsetDp = prefs.getFloat(KEY_RIGHT_OFFSET_DP, 137f).coerceIn(0f, 200f),
            verticalOffsetDp = prefs.getFloat(KEY_VERTICAL_OFFSET_DP, 0f).coerceIn(-8f, 8f),
            hideWhenIdle = prefs.getBoolean(KEY_HIDE_IDLE, false),
            hideWhenOffline = prefs.getBoolean(KEY_HIDE_OFFLINE, true),
            showOnLockscreen = prefs.getBoolean(KEY_SHOW_LOCKSCREEN, false),
            updateIntervalMs = prefs.getLong(KEY_INTERVAL_MS, 1000L).coerceIn(1000L, 3000L)
        )
    }

    private fun writeConfig(cfg: SpeedConfig) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, cfg.isEnabled)
            .putString(KEY_UNIT_TYPE, cfg.unitType.name)
            .putBoolean(KEY_BINARY_BASE, cfg.useBinaryBase)
            .putBoolean(KEY_COMPACT_UNIT, cfg.compactUnit)
            .putString(KEY_DISPLAY_MODE, cfg.displayMode.name)
            .putString(KEY_STACKED_ORDER, cfg.stackedOrder.name)
            .putBoolean(KEY_SHOW_ARROWS, cfg.showArrows)
            .putString(KEY_ARROW_STYLE, cfg.arrowStyle.name)
            .putString(KEY_COLOR_MODE, cfg.colorMode.name)
            .putString(KEY_FONT_WEIGHT, cfg.fontWeight.name)
            .putFloat(KEY_TEXT_SIZE_SP, cfg.textSizeSp)
            .putBoolean(KEY_AUTO_ALIGN_SB, cfg.autoAlignStatusBar)
            .putFloat(KEY_SB_GAP_DP, cfg.statusBarGapDp)
            .putFloat(KEY_RIGHT_OFFSET_DP, cfg.rightOffsetDp)
            .putFloat(KEY_VERTICAL_OFFSET_DP, cfg.verticalOffsetDp)
            .putBoolean(KEY_HIDE_IDLE, cfg.hideWhenIdle)
            .putBoolean(KEY_HIDE_OFFLINE, cfg.hideWhenOffline)
            .putBoolean(KEY_SHOW_LOCKSCREEN, cfg.showOnLockscreen)
            .putLong(KEY_INTERVAL_MS, cfg.updateIntervalMs)
            .apply()
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String?, fallback: T): T {
        if (raw == null) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }

    companion object {
        private const val PREFS_NAME = "nsi_prefs"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_UNIT_TYPE = "unit_type"
        private const val KEY_BINARY_BASE = "binary_base"
        private const val KEY_COMPACT_UNIT = "compact_unit"
        private const val KEY_DISPLAY_MODE = "display_mode"
        private const val KEY_STACKED_ORDER = "stacked_order"
        private const val KEY_SHOW_ARROWS = "show_arrows"
        private const val KEY_ARROW_STYLE = "arrow_style"
        private const val KEY_COLOR_MODE = "color_mode"
        private const val KEY_FONT_WEIGHT = "font_weight"
        private const val KEY_TEXT_SIZE_SP = "text_size_sp"
        private const val KEY_AUTO_ALIGN_SB = "auto_align_sb"
        private const val KEY_SB_GAP_DP = "sb_gap_dp"
        private const val KEY_RIGHT_OFFSET_DP = "right_offset_dp"
        private const val KEY_VERTICAL_OFFSET_DP = "vertical_offset_dp"
        private const val KEY_HIDE_IDLE = "hide_idle"
        private const val KEY_HIDE_OFFLINE = "hide_offline"
        private const val KEY_SHOW_LOCKSCREEN = "show_lockscreen"
        private const val KEY_INTERVAL_MS = "interval_ms"
    }
}
