package com.memorialo.app.feature.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.memorialo.app.MainActivity
import com.memorialo.app.R
import com.memorialo.app.core.database.MemorialoDatabase
import com.memorialo.app.domain.IntensityType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class HabitWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun requestUpdate(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val component = ComponentName(context, HabitWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            val intent = Intent(context, HabitWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }

        private suspend fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray,
        ) {
            val db = MemorialoDatabase.getInstance(context.applicationContext)
            val today = LocalDate.now().toString()
            val habits = db.habitDao().getActiveHabitsOnce()
            val logsByHabit = db.dailyLogDao().getLogsForDate(today).associateBy { it.habitId }

            val completedCount = habits.count { h ->
                (logsByHabit[h.id]?.loggedIntensity ?: 0) >= h.targetIntensity
            }

            val slotIds = listOf(
                Triple(R.id.widget_slot_1, R.id.widget_title_1, R.id.widget_meta_1 to R.id.widget_progress_1),
                Triple(R.id.widget_slot_2, R.id.widget_title_2, R.id.widget_meta_2 to R.id.widget_progress_2),
                Triple(R.id.widget_slot_3, R.id.widget_title_3, R.id.widget_meta_3 to R.id.widget_progress_3),
            )

            appWidgetIds.forEach { widgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_memorialo)
                views.setTextViewText(R.id.widget_summary, "$completedCount / ${habits.size}")

                val openHomeIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val openHomePending = PendingIntent.getActivity(
                    context,
                    widgetId,
                    openHomeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.widget_root, openHomePending)

                if (habits.isEmpty()) {
                    views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
                    slotIds.forEach { (slotId, _, _) -> views.setViewVisibility(slotId, View.GONE) }
                } else {
                    views.setViewVisibility(R.id.widget_empty, View.GONE)
                    slotIds.forEachIndexed { idx, (slotId, titleId, metaAndProg) ->
                        val (metaId, progId) = metaAndProg
                        val habit = habits.getOrNull(idx)
                        if (habit == null) {
                            views.setViewVisibility(slotId, View.GONE)
                        } else {
                            views.setViewVisibility(slotId, View.VISIBLE)
                            val logged = logsByHabit[habit.id]?.loggedIntensity ?: 0
                            val target = habit.targetIntensity.coerceAtLeast(1)
                            val pct = ((logged.toFloat() / target.toFloat()) * 100f).toInt().coerceIn(0, 100)

                            val progressText = if (logged >= target) {
                                "✓ ${habit.currentStreak}d"
                            } else if (habit.intensityType == IntensityType.TIME.name) {
                                "${logged / 60}/${(target / 60).coerceAtLeast(1)}m · ${habit.currentStreak}d"
                            } else {
                                "$logged/$target · ${habit.currentStreak}d"
                            }

                            views.setTextViewText(titleId, habit.title)
                            views.setTextViewText(metaId, progressText)
                            views.setProgressBar(progId, 100, pct, false)

                            val openHabitIntent = Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra(MainActivity.EXTRA_OPEN_HABIT_ID, habit.id)
                            }
                            val openHabitPending = PendingIntent.getActivity(
                                context,
                                (widgetId * 10) + idx + 1,
                                openHabitIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                            )
                            views.setOnClickPendingIntent(slotId, openHabitPending)
                        }
                    }
                }

                manager.updateAppWidget(widgetId, views)
            }
        }
    }
}
