package com.hyoo.assistant.service.tile

import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.hyoo.assistant.service.AssistLauncher

/** Quick Settings tile: one tap opens the floating assistant. */
class HyooTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = "Hyoo"
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = AssistLauncher.intent(this, autoListen = true)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pending = PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                startActivityAndCollapse(pending)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        } catch (error: Exception) {
            // Tile host refused the launch; the notification or widget still work.
        }
    }
}
