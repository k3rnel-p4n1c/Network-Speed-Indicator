package com.networkspeed.indicator.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.networkspeed.indicator.data.SpeedPreferences

class NetworkSpeedTileService : TileService() {

    private var preferences: SpeedPreferences? = null

    override fun onStartListening() {
        super.onStartListening()
        val prefs = SpeedPreferences(this).also { preferences = it }
        updateTileState(prefs.config.value.isEnabled)
    }

    override fun onClick() {
        super.onClick()
        val prefs = preferences ?: SpeedPreferences(this).also { preferences = it }
        val nextEnabled = !prefs.config.value.isEnabled
        prefs.update { it.copy(isEnabled = nextEnabled) }
        updateTileState(nextEnabled)
    }

    override fun onStopListening() {
        super.onStopListening()
        preferences?.unregister()
        preferences = null
    }

    private fun updateTileState(isEnabled: Boolean) {
        val tile = qsTile ?: return
        val serviceActive = NetworkSpeedAccessibilityService.isRunning.value
        tile.state = when {
            !serviceActive -> Tile.STATE_INACTIVE
            isEnabled -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.updateTile()
    }
}
