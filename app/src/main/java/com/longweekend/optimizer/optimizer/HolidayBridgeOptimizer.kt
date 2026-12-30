package com.longweekend.optimizer.optimizer

import com.longweekend.optimizer.model.DayStripItem
import com.longweekend.optimizer.model.DayType
import com.longweekend.optimizer.model.Opportunity
import com.longweekend.optimizer.model.opportunityId
import com.longweekend.optimizer.model.PublicHoliday
import com.longweekend.optimizer.model.SearchDates
import com.longweekend.optimizer.model.WorkWeek
import java.time.DayOfWeek
import java.time.LocalDate

object HolidayBridgeOptimizer {

    private const val MIN_WINDOW_DAYS = 4
    private const val MAX_WINDOW_DAYS = 30

    /**
     * [holidays] should include the following year's holidays too, so breaks that run past
     * 31 December (e.g. Christmas into New Year) count those days correctly.
     * [earliestStart] is inclusive. Years in [missingYears] have no usable calendar.
     */
    fun generateOpportunities(
        holidays: List<PublicHoliday>,
        year: Int,
        leaveBudget: Int,
        seasonFilter: String = "any",
        weekend: Set<DayOfWeek> = WorkWeek.weekend(DayOfWeek.MONDAY),
        dates: SearchDates? = null,
        earliestStart: LocalDate = LocalDate.MIN,
        missingYears: Set<Int> = emptySet()
    ): List<Opportunity> {
        fun isWeekend(date: LocalDate) = date.dayOfWeek in weekend

        val holidayMap = mutableMapOf<LocalDate, PublicHoliday>()
        for (h in holidays) {
            // Regional holidays (e.g. a single German state) are not days off for everyone
            if (!h.global) continue
            try {
                val d = LocalDate.parse(h.date)
                holidayMap.putIfAbsent(d, h)
            } catch (_: Exception) {}
        }

        val opportunities = mutableListOf<Opportunity>()

        val processedIntervals = mutableSetOf<Pair<LocalDate, LocalDate>>()

        // A window can at most be the leave budget plus the surrounding weekends and holidays
        val maxWindowDays = (leaveBudget + 11).coerceIn(MIN_WINDOW_DAYS, MAX_WINDOW_DAYS)

        // The year limits the start, so even a break starting on 31 December can
        // have its only holiday in January. Custom dates limit the entire break.
        val holidayRange = dates ?: SearchDates(
            LocalDate.of(year, 1, 1),
            LocalDate.of(year, 12, 31).plusDays(maxWindowDays - 1L)
        )

        // Every valid break contains a weekday holiday. Weekend holidays still
        // appear in the day strip, but cannot anchor an additional valid break.
        val anchors = holidayMap.keys.filter { it >= earliestStart && it in holidayRange && !isWeekend(it) }
        for (holidayDate in anchors.sorted()) {
            for (windowDays in MIN_WINDOW_DAYS..maxWindowDays) {
                candidate@ for (offset in -(windowDays - 1)..0) {
                    val start = holidayDate.plusDays(offset.toLong())
                    // An expired or unverifiable break must never eliminate a bookable
                    // one in paretoFront, even if they share the same holiday.
                    if (start < earliestStart) continue
                    val end = start.plusDays((windowDays - 1).toLong())

                    // Apply hard limits before ranking so a longer, out-of-range break
                    // cannot displace a valid shorter alternative.
                    if (dates != null) {
                        if (start < dates.start || end > dates.end) continue
                    } else if (start.year != year) continue
                    if (missingYears.isNotEmpty() && (start.year in missingYears || end.year in missingYears)) continue

                    // Only maximal breaks: the days either side must be working days, otherwise
                    // the break could be extended for free (e.g. Sat–Thu around Easter Monday)
                    val isOff = { d: LocalDate -> isWeekend(d) || holidayMap.containsKey(d) }
                    if (start != dates?.start && isOff(start.minusDays(1))) continue
                    if (end != dates?.end && isOff(end.plusDays(1))) continue

                    val intervalKey = Pair(start, end)
                    if (processedIntervals.contains(intervalKey)) continue

                    // Count leave days, holidays, weekends
                    var leaveDaysCount = 0
                    var weekdayHolidayCount = 0
                    val dayItems = mutableListOf<DayStripItem>()

                    var curr = start
                    while (!curr.isAfter(end)) {
                        val holiday = holidayMap[curr]

                        val dayType = when {
                            holiday != null -> {
                                // A holiday on a weekend is still shown, but it saves no leave
                                if (!isWeekend(curr)) weekdayHolidayCount++
                                DayType.PUBLIC_HOLIDAY
                            }
                            isWeekend(curr) -> DayType.WEEKEND
                            else -> {
                                leaveDaysCount++
                                if (leaveDaysCount > leaveBudget) continue@candidate
                                DayType.ANNUAL_LEAVE
                            }
                        }

                        dayItems.add(
                            DayStripItem(
                                date = curr,
                                type = dayType,
                                holidayName = holiday?.name,
                                holidayLocalName = holiday?.localName
                            )
                        )
                        curr = curr.plusDays(1)
                    }

                    if (leaveDaysCount == 0) continue

                    val month = start.monthValue
                    val matchesSeason = when (seasonFilter.lowercase()) {
                        "spring" -> month in 3..5
                        "summer" -> month in 6..8
                        "autumn" -> month in 9..11
                        "winter" -> month == 12 || month <= 2
                        else -> seasonFilter.toIntOrNull()?.let { it == month } ?: true
                    }
                    if (!matchesSeason) continue

                    processedIntervals.add(intervalKey)

                    opportunities.add(
                        Opportunity(
                            id = opportunityId(start, end, dayItems),
                            totalDays = windowDays,
                            leaveDays = leaveDaysCount,
                            // Only holidays that replace a working day, so leave + holidays + weekend days = total
                            publicHolidaysCount = weekdayHolidayCount,
                            startDate = start,
                            endDate = end,
                            days = dayItems
                        )
                    )
                }
            }
        }

        return paretoFront(opportunities).sortedByDescending { it.efficiency }
    }

    /**
     * Drops a break when an overlapping break is at least as good on both axes (no more leave,
     * no fewer days off) and strictly better on one — or identical but starting earlier.
     * What remains is, per holiday cluster, the best break for each leave-day count, so
     * "fewest leave days" and "longest break" sorting both have real choices to order.
     */
    private fun paretoFront(candidates: List<Opportunity>): List<Opportunity> =
        candidates.filter { a ->
            candidates.none { b ->
                b !== a && overlaps(a, b) && b.leaveDays <= a.leaveDays && b.totalDays >= a.totalDays &&
                    (b.leaveDays < a.leaveDays || b.totalDays > a.totalDays || b.startDate < a.startDate)
            }
        }

    private fun overlaps(a: Opportunity, b: Opportunity): Boolean =
        !a.startDate.isAfter(b.endDate) && !b.startDate.isAfter(a.endDate)
}
