package com.networkspeed.indicator.model

import com.networkspeed.indicator.data.DisplayMode
import com.networkspeed.indicator.data.SpeedConfig
import com.networkspeed.indicator.data.StackedOrder
import com.networkspeed.indicator.data.UnitType
import java.util.Locale

data class FormattedLines(
    val topLine: String,
    val bottomLine: String?
)

object SpeedFormatter {

    private val byteUnitsFull = arrayOf("B/s", "KB/s", "MB/s", "GB/s")
    private val byteUnitsCompact = arrayOf("B", "K", "M", "G")
    private val bitUnitsFull = arrayOf("bps", "Kbps", "Mbps", "Gbps")
    private val bitUnitsCompact = arrayOf("b", "K", "M", "G")

    fun formatSingle(bytesPerSecond: Long, config: SpeedConfig): String {
        val safeBytes = bytesPerSecond.coerceAtLeast(0L)
        val rawValue = if (config.unitType == UnitType.BITS) safeBytes * 8.0 else safeBytes.toDouble()
        val base = if (config.useBinaryBase) 1024.0 else 1000.0

        val units = when (config.unitType) {
            UnitType.BITS -> if (config.compactUnit) bitUnitsCompact else bitUnitsFull
            UnitType.BYTES -> if (config.compactUnit) byteUnitsCompact else byteUnitsFull
        }

        var value = rawValue
        var tier = 0
        while (value >= base && tier < units.lastIndex) {
            value /= base
            tier++
        }

        val numberText = when {
            tier == 0 -> String.format(Locale.US, "%.0f", value)
            tier == 1 && value >= 10.0 -> String.format(Locale.US, "%.0f", value)
            value >= 100.0 -> String.format(Locale.US, "%.0f", value)
            else -> String.format(Locale.US, "%.1f", value)
        }

        return if (config.compactUnit) {
            "$numberText${units[tier]}"
        } else {
            "$numberText ${units[tier]}"
        }
    }

    fun formatOverlayLines(
        rxBytesPerSec: Long,
        txBytesPerSec: Long,
        config: SpeedConfig,
        tightArrow: Boolean = false
    ): FormattedLines {
        val separator = if (tightArrow) "" else " "
        val dlPrefix = if (config.showArrows) "${config.arrowStyle.down}$separator" else ""
        val ulPrefix = if (config.showArrows) "${config.arrowStyle.up}$separator" else ""

        val dlText = "$dlPrefix${formatSingle(rxBytesPerSec, config)}"
        val ulText = "$ulPrefix${formatSingle(txBytesPerSec, config)}"

        return when (config.displayMode) {
            DisplayMode.DOWNLOAD_ONLY -> FormattedLines(topLine = dlText, bottomLine = null)
            DisplayMode.UPLOAD_ONLY -> FormattedLines(topLine = ulText, bottomLine = null)
            DisplayMode.BOTH_STACKED -> {
                if (config.stackedOrder == StackedOrder.DOWNLOAD_TOP) {
                    FormattedLines(topLine = dlText, bottomLine = ulText)
                } else {
                    FormattedLines(topLine = ulText, bottomLine = dlText)
                }
            }
        }
    }
}
