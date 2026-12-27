package com.longweekend.optimizer.optimizer

import com.longweekend.optimizer.model.Opportunity

internal enum class PickReason { LONGEST, VALUE, SUMMER, SOON }
internal data class GuidedPick(val plan: Opportunity, val reason: PickReason)

/** One ranking per search. Presentation order in Suggested Breaks is independent. */
internal data class DiscoverRecommendations(
    val guided: List<GuidedPick> = emptyList(),
    val moreIdeas: List<Opportunity> = emptyList(),
    val total: Int = 0
) {
    // Update at most seven displayed plans without invalidating the ranking.
    fun withBookmarks(saved: (Opportunity) -> Boolean): DiscoverRecommendations {
        fun Opportunity.updated(): Opportunity {
            val marked = saved(this)
            return if (marked == isSaved) this else copy(isSaved = marked)
        }
        return copy(
            guided = guided.map { pick ->
                val plan = pick.plan.updated()
                if (pick.plan === plan) pick else pick.copy(plan = plan)
            },
            moreIdeas = moreIdeas.map { it.updated() }
        )
    }
}

private val byLength = compareByDescending<Opportunity> { it.totalDays }
    .thenBy { it.leaveDays }.thenBy { it.startDate }
private val byValue = compareByDescending<Opportunity> { it.efficiency }
    .thenByDescending { it.totalDays }.thenBy { it.startDate }
private val byDate = compareBy<Opportunity> { it.startDate }.then(byLength)

private fun Opportunity.overlaps(other: Opportunity) =
    startDate <= other.endDate && endDate >= other.startDate

internal fun discoverRecommendations(options: List<Opportunity>): DiscoverRecommendations {
    val longest = options.minWithOrNull(byLength) ?: return DiscoverRecommendations()
    val guided = mutableListOf(GuidedPick(longest, PickReason.LONGEST))
    fun distinctPeriod(candidate: Opportunity) = guided.none { candidate.overlaps(it.plan) }

    // Only the carousel may feature a cheaper version of the same holiday.
    val value = options.asSequence().filter { it.leaveDays > 0 }.minWithOrNull(byValue)
    if (value != null && (value.leaveDays < longest.leaveDays || distinctPeriod(value))) {
        guided.add(GuidedPick(value, PickReason.VALUE))
    }
    options.asSequence().filter { it.startDate.monthValue in 6..8 && distinctPeriod(it) }
        .minWithOrNull(byLength)?.let { guided.add(GuidedPick(it, PickReason.SUMMER)) }
    options.asSequence().filter(::distinctPeriod)
        .minWithOrNull(byDate)?.let { guided.add(GuidedPick(it, PickReason.SOON)) }

    // Selecting the best remaining period three times preserves the greedy
    // ordering of More ideas without sorting the entire search result.
    val ideas = mutableListOf<Opportunity>()
    while (ideas.size < 3) {
        val next = options.asSequence()
            .filter { candidate -> !candidate.overlaps(longest) && ideas.none { candidate.overlaps(it) } }
            .minWithOrNull(byValue) ?: break
        ideas.add(next)
    }
    return DiscoverRecommendations(guided, ideas, options.size)
}
