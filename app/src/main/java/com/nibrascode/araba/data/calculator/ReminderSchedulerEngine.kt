package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.ReminderItem
import com.nibrascode.araba.core.model.ReminderStatus
import java.util.concurrent.TimeUnit

object ReminderSchedulerEngine {
  val DOCUMENT_MILESTONE_DAYS = listOf(90, 30, 7, 1, 0)

  fun evaluateDueMilestone(
    reminder: ReminderItem,
    currentOdometerKm: Int?,
    nowMillis: Long = System.currentTimeMillis(),
  ): Int? {
    if (reminder.status == ReminderStatus.COMPLETED) return null
    val snoozedUntil = reminder.snoozedUntilMillis
    if (reminder.status == ReminderStatus.SNOOZED && snoozedUntil != null && snoozedUntil > nowMillis) {
      return null
    }

    val dueMileage = reminder.dueOdometerKm
    if (dueMileage != null && currentOdometerKm != null && currentOdometerKm >= dueMileage) {
      if (reminder.lastNotifiedMilestoneDays != -1) {
        return -1
      }
    }

    val dueDate = reminder.dueDateMillis ?: return null
    val daysRemaining = TimeUnit.MILLISECONDS.toDays(dueDate - nowMillis).toInt()
    val matchingMilestone = DOCUMENT_MILESTONE_DAYS.firstOrNull { milestone ->
      daysRemaining <= milestone && (reminder.lastNotifiedMilestoneDays == null || milestone < reminder.lastNotifiedMilestoneDays)
    }
    return matchingMilestone
  }
}
