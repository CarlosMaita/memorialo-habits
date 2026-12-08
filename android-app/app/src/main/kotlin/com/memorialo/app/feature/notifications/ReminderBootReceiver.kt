package com.memorialo.app.feature.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.memorialo.app.core.database.MemorialoDatabase
import com.memorialo.app.core.database.toDomain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (
            action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = MemorialoDatabase.getInstance(context.applicationContext)
                val habits = db.habitDao().getHabitsWithReminders().map { it.toDomain() }
                HabitReminderScheduler.rescheduleAll(context.applicationContext, habits)
                HabitRecoveryScheduler.ensureScheduled(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
