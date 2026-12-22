package io.github.murtazanasir.speakr.data.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.service.quicksettings.TileService
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import io.github.murtazanasir.speakr.R
import io.github.murtazanasir.speakr.data.recorder.RecorderState
import io.github.murtazanasir.speakr.data.recorder.RecordingService
import io.github.murtazanasir.speakr.data.recorder.WidgetPresets
import io.github.murtazanasir.speakr.data.share.QuickRecordTileService
import io.github.murtazanasir.speakr.ui.capture.QuickRecordActivity

/** Home screen widget: a tap starts a recording, the next tap stops it. */
open class RecordWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        update(context, manager, id)
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        val presets = WidgetPresets(context)
        ids.forEach(presets::remove)
    }

    override fun onRestored(context: Context, oldIds: IntArray, newIds: IntArray) {
        val presets = WidgetPresets(context)
        oldIds.zip(newIds).forEach { (old, new) -> presets.move(old, new) }
    }

    companion object {
        private const val WIDE_DP = 110

        fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                RemoteViews(
                    mapOf(
                        SizeF(40f, 40f) to build(context, id, R.layout.widget_record_small),
                        SizeF(WIDE_DP.toFloat(), 40f) to build(context, id, R.layout.widget_record_wide),
                    ),
                )
            } else {
                val width = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
                build(context, id, if (width >= WIDE_DP) R.layout.widget_record_wide else R.layout.widget_record_small)
            }
            manager.updateAppWidget(id, views)
        }

        /** Shows the present recorder state on every widget and on the Quick Settings tile. */
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            for (type in listOf(RecordWidget::class.java, RecordPresetWidget::class.java)) {
                manager.getAppWidgetIds(ComponentName(context, type)).forEach { update(context, manager, it) }
            }
            runCatching {
                TileService.requestListeningState(context, ComponentName(context, QuickRecordTileService::class.java))
            }
        }

        internal fun build(
            context: Context,
            id: Int,
            layout: Int,
            state: RecorderState = RecordingService.state.value,
        ): RemoteViews {
            val name = WidgetPresets(context)[id]?.name?.ifBlank { null } ?: context.getString(R.string.shortcut_record_short)
            val recording = state.isRecording
            return RemoteViews(context.packageName, layout).apply {
                setInt(R.id.widget_root, "setBackgroundResource",
                    if (recording) R.drawable.widget_bg_recording else R.drawable.widget_bg)
                setImageViewResource(R.id.widget_icon, if (recording) R.drawable.widget_stop else R.drawable.widget_mic)
                setTextViewText(R.id.widget_name, name)
                setViewVisibility(R.id.widget_name, if (recording) View.GONE else View.VISIBLE)
                setViewVisibility(R.id.widget_time, if (recording) View.VISIBLE else View.GONE)
                setChronometer(R.id.widget_time, SystemClock.elapsedRealtime() - state.elapsedMs, null, recording && !state.isPaused)
                setContentDescription(R.id.widget_root,
                    if (recording) context.getString(R.string.widget_stop) else context.getString(R.string.widget_start, name))
                setOnClickPendingIntent(
                    R.id.widget_root,
                    PendingIntent.getActivity(
                        context, id, QuickRecordActivity.toggleIntent(context, id),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    ),
                )
            }
        }
    }
}

/** The same widget, listed on its own because its settings are asked for when it is placed. */
class RecordPresetWidget : RecordWidget()
