package com.imparo.notifier

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class ImparoTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val prefs = Prefs(this)
        val newEnabled = !prefs.enabled
        prefs.enabled = newEnabled
        if (newEnabled) {
            prefs.pauseUntilMs = 0L
            AlarmScheduler.scheduleNext(this, false)
        } else {
            AlarmScheduler.cancelAll(this)
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val prefs = Prefs(this)
        val locked = prefs.waitUntilRated && prefs.hasPendingUnrated
        tile.state = if (prefs.enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = when {
            !prefs.enabled -> "Imparo متوقف"
            locked -> "Imparo 🔒 معلّق"
            else -> "Imparo نشط"
        }
        tile.updateTile()
    }
}
