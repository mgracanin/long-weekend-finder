package com.longweekend.optimizer.repository

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.longweekend.optimizer.model.ChecklistItem
import com.longweekend.optimizer.model.DayType
import com.longweekend.optimizer.model.Opportunity
import com.longweekend.optimizer.model.SavedPlan
import com.longweekend.optimizer.model.inCountry
import com.longweekend.optimizer.model.opportunityId
import java.time.LocalDate
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The breaks the user saved, with their "requested from HR" ticks, persisted in SharedPreferences. */
class SavedPlansRepository internal constructor(
    private val prefs: SharedPreferences,
    private val gson: Gson = createGson(),
    private val writer: Executor
) {

    private val _savedPlans = MutableStateFlow(loadSavedPlans())

    /** Newest first. */
    val savedPlans: StateFlow<List<SavedPlan>> = _savedPlans.asStateFlow()

    fun isPlanSaved(opportunityId: String): Boolean {
        return _savedPlans.value.any { it.opportunity.id == opportunityId }
    }

    /**
     * Saves or removes [opportunity]. When saving, [checkedDates] carries over the
     * "requested from HR" ticks the user already made on the detail screen.
     */
    fun toggleSavePlan(opportunity: Opportunity, checkedDates: Set<LocalDate> = emptySet()): Boolean {
        val currentList = _savedPlans.value.toMutableList()
        val existingIndex = currentList.indexOfFirst { it.opportunity.id == opportunity.id }
        val nowSaved = if (existingIndex >= 0) {
            currentList.removeAt(existingIndex)
            false
        } else {
            val checklist = opportunity.days
                .filter { it.type == DayType.ANNUAL_LEAVE }
                .map { day ->
                    ChecklistItem(
                        date = day.date,
                        title = day.date.format(ChecklistItem.TITLE_FORMAT),
                        isChecked = day.date in checkedDates
                    )
                }
            currentList.add(0, SavedPlan(opportunity.copy(isSaved = true), checklist))
            true
        }
        updateSavedPlans(currentList)
        return nowSaved
    }

    fun restore(plan: SavedPlan) {
        if (!isPlanSaved(plan.opportunity.id)) {
            updateSavedPlans((_savedPlans.value + plan).sortedByDescending { it.savedTimestamp })
        }
    }

    fun setPlanned(id: String, planned: Boolean) {
        updateSavedPlans(_savedPlans.value.map {
            if (it.opportunity.id == id) it.copy(planned = planned) else it
        })
    }

    fun updateChecklistItem(opportunityId: String, date: LocalDate, isChecked: Boolean) {
        val currentList = _savedPlans.value.map { plan ->
            if (plan.opportunity.id != opportunityId) return@map plan
            val index = plan.checklistItems.indexOfFirst { it.date == date }
            if (index < 0 || plan.checklistItems[index].isChecked == isChecked) return@map plan
            val items = plan.checklistItems.toMutableList()
            items[index] = items[index].copy(isChecked = isChecked)
            plan.copy(checklistItems = items)
        }
        updateSavedPlans(currentList)
    }

    private fun updateSavedPlans(plans: List<SavedPlan>) {
        if (plans == _savedPlans.value) return
        _savedPlans.value = plans
        // Publish immediately. Serialize immutable snapshots in order, even after navigation.
        writer.execute {
            if (_savedPlans.value !== plans) return@execute
            prefs.edit().putString(KEY_SAVED_PLANS, gson.toJson(plans)).commit()
        }
    }

    private fun loadSavedPlans(): List<SavedPlan> {
        val json = prefs.getString(KEY_SAVED_PLANS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<SavedPlan>>() {}.type
            gson.fromJson<List<SavedPlan>>(json, type).orEmpty().map { it.withDateIdentity() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // Upgrade the 1.6.0 count-based key in memory. Persist with the next normal edit.
    // Never infer an old schedule from today's settings or merge an ambiguous record.
    private fun SavedPlan.withDateIdentity(): SavedPlan {
        val plan = opportunity
        val country = plan.countryCode ?: return this
        if (plan.id.isNullOrEmpty() || "_leave_" in plan.id) return this
        val oldId = "opp_${plan.startDate}_${plan.endDate}_${plan.leaveDays}".inCountry(country)
        if (plan.id != oldId || plan.days.isNullOrEmpty() || checklistItems.isNullOrEmpty()) return this
        if (plan.days.size != plan.totalDays || plan.days.last().date != plan.endDate ||
            checklistItems.size != plan.leaveDays) return this
        val dates = checklistItems.mapTo(mutableSetOf()) { it.date }
        if (dates.size != plan.leaveDays) return this
        for ((offset, day) in plan.days.withIndex()) {
            if (day.date != plan.startDate.plusDays(offset.toLong())) return this
            if (day.type == DayType.ANNUAL_LEAVE && !dates.remove(day.date)) return this
        }
        if (dates.isNotEmpty()) return this
        val id = opportunityId(plan.startDate, plan.endDate, plan.days).inCountry(country)
        return copy(opportunity = plan.copy(id = id))
    }

    companion object {
        // Kept from when saved plans lived in HolidayRepository, so existing plans are found
        private const val PREFS_NAME = "saved_plans"
        internal const val KEY_SAVED_PLANS = "plans_json"

        @Volatile
        private var instance: SavedPlansRepository? = null

        fun getInstance(context: Context): SavedPlansRepository {
            return instance ?: synchronized(this) {
                instance ?: SavedPlansRepository(
                    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
                    writer = Executors.newSingleThreadExecutor()
                ).also { instance = it }
            }
        }
    }
}
