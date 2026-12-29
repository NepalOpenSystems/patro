package io.github.nepalopensystems.patro.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.core.os.BundleCompat
import io.github.nepalopensystems.patro.MainActivity
import io.github.nepalopensystems.patro.R
import io.github.nepalopensystems.patro.calendar.Places
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.chosenPlaces
import io.github.nepalopensystems.patro.data.Settings
import io.github.nepalopensystems.patro.data.SettingsStore
import io.github.nepalopensystems.patro.homeOf
import io.github.nepalopensystems.patro.nowMinutes
import java.time.ZoneId
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Draws the widgets on the home screen and keeps them up to date. Call it away from the main thread. */
internal object Widgets {
    private const val STEP = 15
    private const val WINDOW_MILLIS = 10 * 60_000L

    /** The part of the system's limit on a widget's pictures that we allow ourselves. */
    private const val MEMORY_SHARE = 0.8f

    /** Redraws every widget and sets the next tick. Does nothing when there are none. */
    suspend fun refresh(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = receivers.mapValues { (_, type) -> manager.getAppWidgetIds(ComponentName(context, type)) }
            .filterValues { it.isNotEmpty() }
        if (ids.isEmpty()) {
            context.getSystemService(AlarmManager::class.java).cancel(tick(context))
            return
        }
        val painter = Painter(context, SettingsStore(context).load())
        for ((kind, widgets) in ids) painter.update(manager, kind, widgets)
        schedule(context)
    }

    suspend fun update(context: Context, kind: WidgetKind, ids: IntArray) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        Painter(context, SettingsStore(context).load()).update(manager, kind, ids)
        schedule(context)
    }

    /** From Android 15 the widget picker shows live pictures, in the person's language, font and colours. */
    suspend fun publishPreviews(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        val manager = AppWidgetManager.getInstance(context) ?: return
        val store = SettingsStore(context)
        val settings = store.load()
        val painter = Painter(context, settings)
        val version = listOf(
            context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime,
            settings.language,
            settings.font,
            settings.showTithi,
        ).joinToString()
        if (store.previewVersion() == version) return
        // The system allows only a few of these an hour. A refused one is tried again next time.
        val all = receivers.map { (kind, type) ->
            val preview = painter.preview(kind)
            try {
                manager.setWidgetPreview(
                    ComponentName(context, type),
                    AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                    preview,
                )
            } catch (_: IllegalArgumentException) {
                // A phone that is still starting up does not know the app's widgets yet.
                false
            }
        }
        if (all.all { it }) store.savePreviewVersion(version)
    }

    /**
     * The next quarter of an hour, or midnight if that is sooner. It never wakes the phone: a tick that falls due while
     * it sleeps arrives as it wakes.
     */
    private fun schedule(context: Context) {
        val now = nowMinutes()
        val minute = here().local(now).minute
        val next = min((minute.toInt() / STEP + 1) * STEP, 1440)
        val at = ((now + next - minute) * 60_000).toLong()
        context.getSystemService(AlarmManager::class.java)
            .setWindow(AlarmManager.RTC, at, WINDOW_MILLIS, tick(context))
    }

    private fun tick(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(WidgetTicker.TICK, null, context, WidgetTicker::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun here() = Places.forZone(ZoneId.systemDefault())

    private class Painter(private val context: Context, settings: Settings) {
        private val content = WidgetContent(settings, homeOf(chosenPlaces(settings, here()), here()), nowMinutes())
        private val art = WidgetArt(context, settings, content)
        private val metrics = context.resources.displayMetrics
        private val light = WidgetColors.of(context, isDark = false)
        private val dark = WidgetColors.of(context, isDark = true)
        private val isNight = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        private val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )

        fun update(manager: AppWidgetManager, kind: WidgetKind, ids: IntArray) {
            for (id in ids) manager.updateAppWidget(id, views(kind, manager.getAppWidgetOptions(id)))
        }

        fun preview(kind: WidgetKind): RemoteViews = views(kind, listOf(SizeF(kind.width, kind.height))).first()

        private fun views(kind: WidgetKind, options: Bundle): RemoteViews {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val sizes = BundleCompat
                    .getParcelableArrayList(options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
                    ?.filter { it.width > 0 && it.height > 0 }
                    ?.distinct()
                if (!sizes.isNullOrEmpty()) return RemoteViews(sizes.zip(views(kind, sizes)).toMap())
            }
            fun size(width: String, height: String): SizeF {
                val w = options.getInt(width).toFloat()
                val h = options.getInt(height).toFloat()
                return if (w > 0 && h > 0) SizeF(w, h) else SizeF(kind.width, kind.height)
            }
            val portrait =
                size(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            val landscape =
                size(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            if (portrait == landscape) return views(kind, listOf(portrait)).first()
            val (wide, tall) = views(kind, listOf(landscape, portrait))
            return RemoteViews(wide, tall)
        }

        /** One picture for each size in dp, or a light and a dark one that the launcher switches between. */
        private fun views(kind: WidgetKind, sizes: List<SizeF>): List<RemoteViews> {
            val both = kind.themed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            val pixels = sizes.sumOf { (it.width * it.height).toDouble() } * metrics.density * metrics.density *
                if (both) 2 else 1
            val limit = 1.5 * metrics.widthPixels * metrics.heightPixels * MEMORY_SHARE
            val density = metrics.density * min(1.0, sqrt(limit / pixels)).toFloat()
            return sizes.map { size ->
                val width = ceil(size.width * density).roundToInt()
                val height = ceil(size.height * density).roundToInt()
                RemoteViews(context.packageName, R.layout.widget).apply {
                    setContentDescription(R.id.widget, content.description)
                    setOnClickPendingIntent(R.id.widget, open)
                    if (both) {
                        setPictures(kind, width, height)
                    } else {
                        setImageViewBitmap(R.id.widget, art.draw(kind, width, height, if (isNight) dark else light))
                    }
                }
            }
        }

        @RequiresApi(Build.VERSION_CODES.S)
        private fun RemoteViews.setPictures(kind: WidgetKind, width: Int, height: Int) = setIcon(
            R.id.widget,
            "setImageIcon",
            Icon.createWithBitmap(art.draw(kind, width, height, light)),
            Icon.createWithBitmap(art.draw(kind, width, height, dark)),
        )
    }
}
