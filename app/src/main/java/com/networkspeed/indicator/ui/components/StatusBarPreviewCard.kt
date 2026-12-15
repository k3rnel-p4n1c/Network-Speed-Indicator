package com.networkspeed.indicator.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.networkspeed.indicator.R
import com.networkspeed.indicator.data.ColorMode
import com.networkspeed.indicator.data.SpeedConfig
import com.networkspeed.indicator.data.WeightOption
import com.networkspeed.indicator.model.NetworkSpeedSample
import com.networkspeed.indicator.model.SpeedFormatter

@Composable
fun StatusBarPreviewCard(
    config: SpeedConfig,
    liveSample: NetworkSpeedSample,
    modifier: Modifier = Modifier
) {
    var previewDark by remember { mutableStateOf(true) }

    val previewRx = if (liveSample.rxBytesPerSec > 0L) liveSample.rxBytesPerSec else 14_800_000L
    val previewTx = if (liveSample.txBytesPerSec > 0L) liveSample.txBytesPerSec else 2_350_000L
    val lines = SpeedFormatter.formatOverlayLines(previewRx, previewTx, config)

    val barBg = if (previewDark) Color(0xFF0E1015) else Color(0xFFF3F6FC)
    val systemIconColor = if (previewDark) Color(0xF2FFFFFF) else Color(0xDE1A1C1E)

    val speedColor = when (config.colorMode) {
        ColorMode.WHITE -> Color(0xF2FFFFFF)
        ColorMode.BLACK -> Color(0xDE1A1C1E)
        ColorMode.DYNAMIC_ACCENT -> MaterialTheme.colorScheme.primary
        ColorMode.AUTO -> systemIconColor
    }

    val composeWeight = when (config.fontWeight) {
        WeightOption.NORMAL -> FontWeight.Normal
        WeightOption.MEDIUM -> FontWeight.Medium
        WeightOption.SEMIBOLD -> FontWeight.SemiBold
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.preview_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PreviewModeChip(
                        label = stringResource(R.string.preview_bg_dark),
                        selected = previewDark,
                        onClick = { previewDark = true }
                    )
                    PreviewModeChip(
                        label = stringResource(R.string.preview_bg_light),
                        selected = !previewDark,
                        onClick = { previewDark = false }
                    )
                }
            }

            // Simulated Android status bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 12.dp, bottomEnd = 12.dp))
                    .background(barBg)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 12.dp, bottomEnd = 12.dp)
                    )
                    .padding(horizontal = 16.dp)
            ) {
                // Left clock
                Text(
                    text = "17:08",
                    color = systemIconColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.align(Alignment.CenterStart)
                )

                // Center Pixel punch-hole camera
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(Color.Black)
                        .border(1.dp, Color(0xFF2B2E36), CircleShape)
                        .align(Alignment.Center)
                )

                // Right cluster: speed indicator + existing system icons
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (config.isEnabled) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            val speedStyle = TextStyle(
                                color = speedColor,
                                fontSize = config.textSizeSp.sp,
                                fontWeight = composeWeight,
                                lineHeight = (config.textSizeSp * 1.02f).sp,
                                fontFeatureSettings = "tnum"
                            )
                            Text(
                                text = lines.topLine,
                                style = speedStyle,
                                maxLines = 1,
                                textAlign = TextAlign.End
                            )
                            if (lines.bottomLine != null) {
                                Text(
                                    text = lines.bottomLine,
                                    style = speedStyle,
                                    maxLines = 1,
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = systemIconColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Icon(
                            imageVector = Icons.Rounded.SignalCellularAlt,
                            contentDescription = null,
                            tint = systemIconColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Icon(
                            imageVector = Icons.Rounded.BatteryFull,
                            contentDescription = null,
                            tint = systemIconColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Live measured speed pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiveMetricPill(
                    label = stringResource(R.string.preview_live_download),
                    value = SpeedFormatter.formatSingle(liveSample.rxBytesPerSec, config),
                    isDownload = true,
                    modifier = Modifier.weight(1f)
                )
                LiveMetricPill(
                    label = stringResource(R.string.preview_live_upload),
                    value = SpeedFormatter.formatSingle(liveSample.txBytesPerSec, config),
                    isDownload = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PreviewModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = fg
        )
    }
}

@Composable
private fun LiveMetricPill(
    label: String,
    value: String,
    isDownload: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isDownload) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
