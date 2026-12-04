package com.aethertune.optimizer.service

import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.aethertune.optimizer.engine.TuneRepository

class FpsTileService : TileService() {
    override fun onStartListening() {
        render(TuneRepository(this).fpsEnabled)
    }

    override fun onClick() {
        val repo = TuneRepository(this)
        val next = !repo.fpsEnabled
        renderUnavailable()
        Thread {
            repo.applyFps(next)
            Handler(Looper.getMainLooper()).post { render(repo.fpsEnabled) }
        }.start()
    }

    private fun render(on: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "FPS"
        tile.updateTile()
    }

    private fun renderUnavailable() {
        val tile = qsTile ?: return
        tile.state = Tile.STATE_UNAVAILABLE
        tile.updateTile()
    }
}
