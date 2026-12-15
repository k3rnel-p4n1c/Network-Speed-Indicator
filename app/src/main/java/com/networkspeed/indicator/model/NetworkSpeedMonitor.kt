package com.networkspeed.indicator.model

import android.net.TrafficStats
import android.os.SystemClock

data class NetworkSpeedSample(
    val rxBytesPerSec: Long = 0L,
    val txBytesPerSec: Long = 0L
) {
    val totalBytesPerSec: Long get() = rxBytesPerSec + txBytesPerSec
}

class NetworkSpeedMonitor {

    private class DirectionTracker {
        private var lastBytes: Long = TrafficStats.UNSUPPORTED.toLong()
        private var lastChangeMs: Long = 0L
        private var lastRate: Long = 0L

        fun reset(bytes: Long, nowMs: Long) {
            lastBytes = bytes
            lastChangeMs = nowMs
            lastRate = 0L
        }

        fun update(currentBytes: Long, nowMs: Long, staleZeroThresholdMs: Long): Long {
            if (currentBytes == TrafficStats.UNSUPPORTED.toLong() || currentBytes < 0L) {
                lastRate = 0L
                return 0L
            }

            if (lastChangeMs == 0L || lastBytes < 0L) {
                lastBytes = currentBytes
                lastChangeMs = nowMs
                lastRate = 0L
                return 0L
            }

            if (currentBytes != lastBytes) {
                val elapsedMs = (nowMs - lastChangeMs).coerceAtLeast(150L)
                val delta = (currentBytes - lastBytes).coerceAtLeast(0L)
                lastBytes = currentBytes
                lastChangeMs = nowMs
                lastRate = (delta * 1000L) / elapsedMs
            } else {
                // Kernel/TrafficStats often refreshes counters on a ~1s cadence.
                // Hold the last measured rate across intermediate 0.5s ticks until truly idle.
                val staleMs = nowMs - lastChangeMs
                if (staleMs >= staleZeroThresholdMs) {
                    lastRate = 0L
                    lastChangeMs = nowMs
                }
            }

            return lastRate
        }
    }

    private val rxTracker = DirectionTracker()
    private val txTracker = DirectionTracker()

    fun reset() {
        val nowMs = SystemClock.elapsedRealtime()
        rxTracker.reset(TrafficStats.getTotalRxBytes(), nowMs)
        txTracker.reset(TrafficStats.getTotalTxBytes(), nowMs)
    }

    fun sample(updateIntervalMs: Long = 1000L): NetworkSpeedSample {
        val nowMs = SystemClock.elapsedRealtime()
        val staleZeroThresholdMs = maxOf(updateIntervalMs + 350L, 1250L)
        val rxRate = rxTracker.update(TrafficStats.getTotalRxBytes(), nowMs, staleZeroThresholdMs)
        val txRate = txTracker.update(TrafficStats.getTotalTxBytes(), nowMs, staleZeroThresholdMs)
        return NetworkSpeedSample(
            rxBytesPerSec = rxRate,
            txBytesPerSec = txRate
        )
    }
}
