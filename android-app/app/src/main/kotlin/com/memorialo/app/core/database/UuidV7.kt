package com.memorialo.app.core.database

import java.security.SecureRandom
import java.util.UUID

object UuidV7 {
    private val random = SecureRandom()

    /**
     * Generates an RFC 9562 time-ordered UUIDv7 string for offline-first entity creation.
     */
    fun nextString(timestampMs: Long = System.currentTimeMillis()): String {
        val msb = (timestampMs and 0xFFFFFFFFFFFFL shl 16) or
            0x7000L or
            (random.nextInt(0x1000).toLong() and 0x0FFFL)

        val lsbRandom = random.nextLong()
        val lsb = (lsbRandom and 0x3FFFFFFFFFFFFFFFL) or Long.MIN_VALUE
        return UUID(msb, lsb).toString()
    }
}
