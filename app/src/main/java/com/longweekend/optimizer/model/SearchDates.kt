package com.longweekend.optimizer.model

import java.io.Serializable
import java.time.LocalDate

/** Inclusive limits for the whole break, unlike month and season filters on its start. */
data class SearchDates(val start: LocalDate, val end: LocalDate) : Serializable {
    init {
        require(!end.isBefore(start))
    }

    val years: IntRange get() = start.year..end.year

    operator fun contains(date: LocalDate) = date >= start && date <= end

    fun remainingAfter(today: LocalDate): SearchDates? {
        val first = maxOf(start, today.plusDays(1))
        if (end < first.plusDays(MIN_DAYS - 1)) return null
        return if (first == start) this else copy(start = first)
    }

    companion object {
        const val MIN_DAYS = 4L
    }
}
