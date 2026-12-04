package com.memorialo.app.core.export

import com.memorialo.app.core.database.MemorialoDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

object HabitDataExporter {
    private val prettyJson = Json { prettyPrint = true }

    suspend fun exportJson(db: MemorialoDatabase): String = withContext(Dispatchers.IO) {
        val habits = db.habitDao().getAllNonDeleted()
        val root = buildJsonObject {
            put("app", "Memorialo")
            put("exportedAt", Instant.now().toString())
            put(
                "habits",
                buildJsonArray {
                    habits.forEach { habit ->
                        val logs = db.dailyLogDao().getLogsForHabit(habit.id)
                        add(
                            buildJsonObject {
                                put("id", habit.id)
                                put("desire", habit.desire)
                                put("title", habit.title)
                                put("intensityType", habit.intensityType)
                                put("targetIntensity", habit.targetIntensity)
                                put("intensityUnit", habit.intensityUnit)
                                put("startedOn", habit.startedOn)
                                put("isArchived", habit.isArchived == 1)
                                put("currentStreak", habit.currentStreak)
                                put("bestStreak", habit.bestStreak)
                                put("consolidatedDaysCount", habit.consolidatedDaysCount)
                                put(
                                    "logs",
                                    buildJsonArray {
                                        logs.forEach { log ->
                                            add(
                                                buildJsonObject {
                                                    put("logDate", log.logDate)
                                                    put("loggedIntensity", log.loggedIntensity)
                                                    put("manualIntensity", log.manualIntensity)
                                                    put("timerIntensitySeconds", log.timerIntensitySeconds)
                                                    put("targetSnapshot", log.targetSnapshot)
                                                    put("status", log.status)
                                                    if (!log.notes.isNullOrBlank()) {
                                                        put("notes", log.notes)
                                                    }
                                                },
                                            )
                                        }
                                    },
                                )
                            },
                        )
                    }
                },
            )
        }
        prettyJson.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), root)
    }

    suspend fun exportCsv(db: MemorialoDatabase): String = withContext(Dispatchers.IO) {
        val habits = db.habitDao().getAllNonDeleted()
        val sb = StringBuilder()
        sb.appendLine(
            "habit_id,desire,habit_title,intensity_type,intensity_unit,is_archived,log_date,logged_intensity,target_intensity,status,notes",
        )
        habits.forEach { habit ->
            val logs = db.dailyLogDao().getLogsForHabit(habit.id)
            if (logs.isEmpty()) {
                sb.appendLine(
                    listOf(
                        habit.id,
                        habit.desire,
                        habit.title,
                        habit.intensityType,
                        habit.intensityUnit,
                        (habit.isArchived == 1).toString(),
                        "",
                        "0",
                        habit.targetIntensity.toString(),
                        "NONE",
                        "",
                    ).joinToString(",") { csvEscape(it) },
                )
            } else {
                logs.forEach { log ->
                    sb.appendLine(
                        listOf(
                            habit.id,
                            habit.desire,
                            habit.title,
                            habit.intensityType,
                            habit.intensityUnit,
                            (habit.isArchived == 1).toString(),
                            log.logDate,
                            log.loggedIntensity.toString(),
                            log.targetSnapshot.toString(),
                            log.status,
                            log.notes ?: "",
                        ).joinToString(",") { csvEscape(it) },
                    )
                }
            }
        }
        sb.toString()
    }

    private fun csvEscape(raw: String): String {
        val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        if (!needsQuotes) return raw
        return "\"${raw.replace("\"", "\"\"")}\""
    }
}
