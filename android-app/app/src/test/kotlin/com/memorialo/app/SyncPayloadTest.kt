package com.memorialo.app

import com.memorialo.app.core.database.UuidV7
import com.memorialo.app.core.network.SyncMutationDto
import com.memorialo.app.core.network.SyncPushRequestDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPayloadTest {

    @Test
    fun `generates unique UUIDv7 IDs and serializes Delta Sync push batch`() {
        val id1 = UuidV7.nextString(1_700_000_000_000L)
        val id2 = UuidV7.nextString(1_700_000_000_100L)
        assertNotEquals(id1, id2)
        assertEquals(36, id1.length)
        assertTrue(id1.substring(14, 15) == "7") // UUID version 7

        val push = SyncPushRequestDto(
            deviceId = "dev-01",
            mutations = listOf(
                SyncMutationDto(
                    mutationId = id2,
                    entityType = "HABIT",
                    entityId = id1,
                    operation = "UPSERT",
                    clientUpdatedAt = "2026-12-03T12:00:00Z",
                    payload = buildJsonObject {
                        put("desire", "Ser un Sr. Developer")
                        put("title", "Estudiar programación")
                        put("intensityType", "TIME")
                        put("targetIntensity", 7200)
                        put("intensityUnit", "min")
                        put("frequencyType", "DAILY")
                        put("frequencyValue", 127)
                        put("startedOn", "2026-12-03")
                    },
                ),
            ),
        )
        val encoded = Json.encodeToString(SyncPushRequestDto.serializer(), push)
        val decoded = Json.decodeFromString(SyncPushRequestDto.serializer(), encoded)
        assertEquals(1, decoded.mutations.size)
        assertEquals("HABIT", decoded.mutations[0].entityType)
    }
}
