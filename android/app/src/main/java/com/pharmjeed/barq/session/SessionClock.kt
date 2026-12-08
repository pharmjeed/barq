package com.pharmjeed.barq.session

import java.time.LocalDate

enum class SessionStatus { OK, WARNING, OVER }

/**
 * Daily foreground play time per profile (spec §6): a gentle spoken notice two minutes before the limit,
 * Goodbye at the limit. Pure logic; the ticking lives in AppModel.
 */
class SessionClock(private val limitMinutes: Int, private val extraMinutes: Int = 0) {
    val limitSeconds: Int get() = (limitMinutes + extraMinutes).coerceAtLeast(1) * 60

    fun status(usedSeconds: Int): SessionStatus = when {
        usedSeconds >= limitSeconds -> SessionStatus.OVER
        usedSeconds >= limitSeconds - WARNING_SECONDS -> SessionStatus.WARNING
        else -> SessionStatus.OK
    }

    companion object {
        const val WARNING_SECONDS = 120
        val LIMIT_CHOICES = listOf(10, 15, 20, 30, 45)
        const val EXTENSION_MINUTES = 10

        /** The day key used in playSeconds / playMinutes (yyyy-MM-dd, local time). */
        fun todayKey(): String = LocalDate.now().toString()
    }
}
