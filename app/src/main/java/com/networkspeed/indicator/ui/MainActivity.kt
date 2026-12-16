package com.networkspeed.indicator.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.networkspeed.indicator.R
import com.networkspeed.indicator.data.ArrowStyle
import com.networkspeed.indicator.data.ColorMode
import com.networkspeed.indicator.data.DisplayMode
import com.networkspeed.indicator.data.SpeedConfig
import com.networkspeed.indicator.data.SpeedPreferences
import com.networkspeed.indicator.data.StackedOrder
import com.networkspeed.indicator.data.UnitType
import com.networkspeed.indicator.data.WeightOption
import com.networkspeed.indicator.model.NetworkSpeedMonitor
import com.networkspeed.indicator.model.NetworkSpeedSample
import com.networkspeed.indicator.service.NetworkSpeedAccessibilityService
import com.networkspeed.indicator.ui.components.StatusBarPreviewCard
import com.networkspeed.indicator.ui.theme.NetworkSpeedIndicatorTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private lateinit var preferences: SpeedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        preferences = SpeedPreferences(this)

        setContent {
            NetworkSpeedIndicatorTheme {
                MainScreen(preferences = preferences)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::preferences.isInitialized) {
            preferences.unregister()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(preferences: SpeedPreferences) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val config by preferences.config.collectAsStateWithLifecycle()
    val serviceFlowRunning by NetworkSpeedAccessibilityService.isRunning.collectAsStateWithLifecycle()
    var systemServiceEnabled by remember { mutableStateOf(isAccessibilityServiceEnabled(context)) }
    val isServiceActive = serviceFlowRunning || systemServiceEnabled

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                systemServiceEnabled = isAccessibilityServiceEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var liveSample by remember { mutableStateOf(NetworkSpeedSample()) }
    LaunchedEffect(config.updateIntervalMs) {
        val monitor = NetworkSpeedMonitor()
        monitor.reset()
        while (isActive) {
            delay(config.updateIntervalMs)
            liveSample = monitor.sample(config.updateIntervalMs)
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text(text = stringResource(R.string.app_name))
                        Text(
                            text = stringResource(R.string.header_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ServiceStatusCard(
                    isServiceActive = isServiceActive,
                    isOverlayEnabled = config.isEnabled,
                    onToggleOverlay = { enabled ->
                        preferences.update { it.copy(isEnabled = enabled) }
                    },
                    onOpenAccessibility = { openAccessibilitySettings(context) },
                    onOpenAppInfo = { openAppInfoSettings(context) }
                )
            }

            item {
                StatusBarPreviewCard(
                    config = config,
                    liveSample = liveSample
                )
            }

            item {
                SettingsGroupCard(title = stringResource(R.string.section_units)) {
                    OptionLabel(stringResource(R.string.unit_type_label))
                    SegmentedChoiceRow(
                        options = listOf(
                            UnitType.BITS to stringResource(R.string.unit_bits),
                            UnitType.BYTES to stringResource(R.string.unit_bytes)
                        ),
                        selected = config.unitType,
                        onSelect = { unit -> preferences.update { it.copy(unitType = unit) } }
                    )

                    Spacer(Modifier.height(10.dp))
                    OptionLabel(stringResource(R.string.base_label))
                    SegmentedChoiceRow(
                        options = listOf(
                            false to stringResource(R.string.base_decimal),
                            true to stringResource(R.string.base_binary)
                        ),
                        selected = config.useBinaryBase,
                        onSelect = { binary -> preferences.update { it.copy(useBinaryBase = binary) } }
                    )

                    SettingsDivider()
                    SwitchRow(
                        title = stringResource(R.string.compact_unit_title),
                        subtitle = stringResource(R.string.compact_unit_desc),
                        checked = config.compactUnit,
                        onCheckedChange = { checked -> preferences.update { it.copy(compactUnit = checked) } }
                    )
                }
            }

            item {
                SettingsGroupCard(title = stringResource(R.string.section_layout)) {
                    OptionLabel(stringResource(R.string.direction_mode_label))
                    SegmentedChoiceRow(
                        options = listOf(
                            DisplayMode.BOTH_STACKED to stringResource(R.string.dir_both),
                            DisplayMode.DOWNLOAD_ONLY to stringResource(R.string.dir_download),
                            DisplayMode.UPLOAD_ONLY to stringResource(R.string.dir_upload)
                        ),
                        selected = config.displayMode,
                        onSelect = { mode -> preferences.update { it.copy(displayMode = mode) } }
                    )

                    AnimatedVisibility(visible = config.displayMode == DisplayMode.BOTH_STACKED) {
                        Column {
                            Spacer(Modifier.height(10.dp))
                            OptionLabel(stringResource(R.string.stacked_order_label))
                            SegmentedChoiceRow(
                                options = listOf(
                                    StackedOrder.DOWNLOAD_TOP to stringResource(R.string.order_dl_top),
                                    StackedOrder.UPLOAD_TOP to stringResource(R.string.order_ul_top)
                                ),
                                selected = config.stackedOrder,
                                onSelect = { order -> preferences.update { it.copy(stackedOrder = order) } }
                            )
                        }
                    }

                    SettingsDivider()
                    SwitchRow(
                        title = stringResource(R.string.show_arrows_title),
                        subtitle = stringResource(R.string.show_arrows_desc),
                        checked = config.showArrows,
                        onCheckedChange = { checked -> preferences.update { it.copy(showArrows = checked) } }
                    )

                    AnimatedVisibility(visible = config.showArrows) {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            OptionLabel(stringResource(R.string.arrow_style_label))
                            SegmentedChoiceRow(
                                options = listOf(
                                    ArrowStyle.SLIM to stringResource(R.string.arrow_slim),
                                    ArrowStyle.TRIANGLE to stringResource(R.string.arrow_triangle)
                                ),
                                selected = config.arrowStyle,
                                onSelect = { style -> preferences.update { it.copy(arrowStyle = style) } }
                            )
                        }
                    }
                }
            }

            item {
                SettingsGroupCard(title = stringResource(R.string.section_appearance)) {
                    OptionLabel(stringResource(R.string.color_mode_label))
                    SegmentedChoiceRow(
                        options = listOf(
                            ColorMode.AUTO to stringResource(R.string.color_auto),
                            ColorMode.WHITE to stringResource(R.string.color_white),
                            ColorMode.BLACK to stringResource(R.string.color_black),
                            ColorMode.DYNAMIC_ACCENT to stringResource(R.string.color_accent)
                        ),
                        selected = config.colorMode,
                        onSelect = { color -> preferences.update { it.copy(colorMode = color) } }
                    )

                    Spacer(Modifier.height(10.dp))
                    OptionLabel(stringResource(R.string.font_weight_label))
                    SegmentedChoiceRow(
                        options = listOf(
                            WeightOption.NORMAL to stringResource(R.string.weight_normal),
                            WeightOption.MEDIUM to stringResource(R.string.weight_medium),
                            WeightOption.SEMIBOLD to stringResource(R.string.weight_semibold)
                        ),
                        selected = config.fontWeight,
                        onSelect = { w -> preferences.update { it.copy(fontWeight = w) } }
                    )

                    SettingsDivider()
                    SliderRow(
                        title = stringResource(R.string.text_size_label),
                        valueLabel = String.format(Locale.US, "%.1f sp", config.textSizeSp),
                        value = config.textSizeSp,
                        valueRange = 7.5f..14.0f,
                        onValueChange = { v ->
                            val snapped = (v * 2f).roundToInt() / 2f
                            preferences.update { it.copy(textSizeSp = snapped) }
                        }
                    )

                    Spacer(Modifier.height(6.dp))
                    SwitchRow(
                        title = stringResource(R.string.auto_align_sb_title),
                        subtitle = stringResource(R.string.auto_align_sb_desc),
                        checked = config.autoAlignStatusBar,
                        onCheckedChange = { checked -> preferences.update { it.copy(autoAlignStatusBar = checked) } }
                    )

                    Spacer(Modifier.height(6.dp))
                    if (config.autoAlignStatusBar) {
                        SliderRow(
                            title = stringResource(R.string.sb_gap_label),
                            valueLabel = "${config.statusBarGapDp.roundToInt()} dp",
                            value = config.statusBarGapDp,
                            valueRange = 0f..24f,
                            onValueChange = { v ->
                                preferences.update { it.copy(statusBarGapDp = v.roundToInt().toFloat()) }
                            }
                        )
                    } else {
                        SliderRow(
                            title = stringResource(R.string.right_offset_label),
                            subtitle = stringResource(R.string.right_offset_hint),
                            valueLabel = "${config.rightOffsetDp.roundToInt()} dp",
                            value = config.rightOffsetDp,
                            valueRange = 0f..200f,
                            onValueChange = { v ->
                                preferences.update { it.copy(rightOffsetDp = v.roundToInt().toFloat()) }
                            }
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    SliderRow(
                        title = stringResource(R.string.vertical_offset_label),
                        valueLabel = "${config.verticalOffsetDp.roundToInt()} dp",
                        value = config.verticalOffsetDp,
                        valueRange = -8f..8f,
                        onValueChange = { v ->
                            preferences.update { it.copy(verticalOffsetDp = v.roundToInt().toFloat()) }
                        }
                    )
                }
            }

            item {
                SettingsGroupCard(title = stringResource(R.string.section_behavior)) {
                    SwitchRow(
                        title = stringResource(R.string.hide_idle_title),
                        subtitle = stringResource(R.string.hide_idle_desc),
                        checked = config.hideWhenIdle,
                        onCheckedChange = { checked -> preferences.update { it.copy(hideWhenIdle = checked) } }
                    )

                    SettingsDivider()
                    SwitchRow(
                        title = stringResource(R.string.hide_offline_title),
                        subtitle = stringResource(R.string.hide_offline_desc),
                        checked = config.hideWhenOffline,
                        onCheckedChange = { checked -> preferences.update { it.copy(hideWhenOffline = checked) } }
                    )

                    SettingsDivider()
                    SwitchRow(
                        title = stringResource(R.string.show_lockscreen_title),
                        subtitle = stringResource(R.string.show_lockscreen_desc),
                        checked = config.showOnLockscreen,
                        onCheckedChange = { checked -> preferences.update { it.copy(showOnLockscreen = checked) } }
                    )

                    SettingsDivider()
                    OptionLabel(stringResource(R.string.refresh_interval_label))
                    SegmentedChoiceRow(
                        options = listOf(
                            1000L to "1 s",
                            2000L to "2 s",
                            3000L to "3 s"
                        ),
                        selected = config.updateIntervalMs,
                        onSelect = { ms -> preferences.update { it.copy(updateIntervalMs = ms) } }
                    )

                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = { preferences.resetDefaults() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(text = stringResource(R.string.reset_defaults))
                    }
                }
            }

            item {
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun ServiceStatusCard(
    isServiceActive: Boolean,
    isOverlayEnabled: Boolean,
    onToggleOverlay: (Boolean) -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenAppInfo: () -> Unit
) {
    val containerColor = when {
        !isServiceActive -> MaterialTheme.colorScheme.errorContainer
        isOverlayEnabled -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        !isServiceActive -> MaterialTheme.colorScheme.onErrorContainer
        isOverlayEnabled -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = containerColor
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = when {
                            !isServiceActive -> Icons.Rounded.AccessibilityNew
                            isOverlayEnabled -> Icons.Rounded.CheckCircle
                            else -> Icons.Rounded.PauseCircle
                        },
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = when {
                            !isServiceActive -> stringResource(R.string.status_needs_permission)
                            isOverlayEnabled -> stringResource(R.string.status_active)
                            else -> stringResource(R.string.status_paused)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor
                    )
                }

                if (isServiceActive) {
                    Switch(
                        checked = isOverlayEnabled,
                        onCheckedChange = onToggleOverlay
                    )
                }
            }

            if (!isServiceActive) {
                Text(
                    text = stringResource(R.string.status_needs_permission_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.restricted_hint_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = contentColor
                            )
                            Text(
                                text = stringResource(R.string.restricted_hint_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenAccessibility,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(text = stringResource(R.string.btn_open_accessibility))
                    }
                    FilledTonalButton(
                        onClick = onOpenAppInfo,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(text = stringResource(R.string.btn_open_app_info))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun OptionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun <T> SegmentedChoiceRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size)
            ) {
                Text(
                    text = label,
                    maxLines = 1,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    subtitle: String? = null,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 12.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

private fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
    val expected = ComponentName(context, NetworkSpeedAccessibilityService::class.java)
    val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
    return enabledServices.any { info ->
        ComponentName.unflattenFromString(info.id) == expected ||
            (info.resolveInfo?.serviceInfo?.let {
                it.packageName == context.packageName &&
                    it.name == NetworkSpeedAccessibilityService::class.java.name
            } == true)
    }
}

private fun openAccessibilitySettings(context: Context) {
    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

private fun openAppInfoSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
