package io.github.nepalopensystems.patro.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** One entry in the widget picker. */
internal abstract class PatroWidget(private val kind: WidgetKind) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        inBackground { Widgets.update(context, kind, ids) }

    /** The person has resized the widget. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        inBackground { Widgets.update(context, kind, intArrayOf(id)) }
}

internal class TodayWidget : PatroWidget(WidgetKind.TODAY)

internal class DateWidget : PatroWidget(WidgetKind.DATE)

internal class SmallDateWidget : PatroWidget(WidgetKind.SMALL_DATE)

internal class MoonWidget : PatroWidget(WidgetKind.MOON)

internal class WeekWidget : PatroWidget(WidgetKind.WEEK)

internal class WeekStripWidget : PatroWidget(WidgetKind.WEEK_STRIP)

internal class MonthWidget : PatroWidget(WidgetKind.MONTH)

internal val receivers: Map<WidgetKind, Class<out PatroWidget>> = mapOf(
    WidgetKind.TODAY to TodayWidget::class.java,
    WidgetKind.DATE to DateWidget::class.java,
    WidgetKind.SMALL_DATE to SmallDateWidget::class.java,
    WidgetKind.MOON to MoonWidget::class.java,
    WidgetKind.WEEK to WeekWidget::class.java,
    WidgetKind.WEEK_STRIP to WeekStripWidget::class.java,
    WidgetKind.MONTH to MonthWidget::class.java,
)

/** Moves the sun along and turns the day over. Also runs when the clock or time zone is changed. */
internal class WidgetTicker : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED ->
                inBackground { Widgets.refresh(context) }
        }
    }

    companion object {
        const val TICK = "io.github.nepalopensystems.patro.WIDGET_TICK"
    }
}

private fun BroadcastReceiver.inBackground(work: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.Default).launch {
        try {
            work()
        } finally {
            pending.finish()
        }
    }
}
