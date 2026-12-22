package io.github.murtazanasir.speakr.data.share

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.murtazanasir.speakr.data.recorder.RecordingService
import io.github.murtazanasir.speakr.ui.capture.QuickRecordActivity

class QuickRecordTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.let { tile ->
            val rec = RecordingService.state.value.isRecording
            tile.state = if (rec) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.label = if (rec) "Recording..." else "Record in Speakr"
            tile.updateTile()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        val intent = QuickRecordActivity.toggleIntent(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
