package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.BudgetAlertStatus
import com.nibrascode.araba.core.model.BudgetEvaluation
import com.nibrascode.araba.core.model.BudgetPeriod
import com.nibrascode.araba.core.model.ExpenseBudget
import com.nibrascode.araba.core.model.UnifiedExpenseItem
import com.nibrascode.araba.core.model.Vehicle
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

object BudgetEvaluator {

  fun evaluateAll(
    budgets: List<ExpenseBudget>,
    expenses: List<UnifiedExpenseItem>,
    vehicles: List<Vehicle>,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): List<BudgetEvaluation> {
    if (budgets.isEmpty()) return emptyList()
    val nowZdt = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
    val vehicleTitles = vehicles.associate { it.id to it.displayTitle }

    return budgets.map { budget ->
      val periodKey = when (budget.period) {
        BudgetPeriod.MONTHLY -> "${nowZdt.year}-${nowZdt.monthValue.toString().padStart(2, '0')}"
        BudgetPeriod.YEARLY -> "${nowZdt.year}"
      }

      val matching = expenses.filter { item ->
        val itemZdt = Instant.ofEpochMilli(item.dateMillis).atZone(zoneId)
        val inPeriod = when (budget.period) {
          BudgetPeriod.MONTHLY -> itemZdt.year == nowZdt.year && itemZdt.monthValue == nowZdt.monthValue
          BudgetPeriod.YEARLY -> itemZdt.year == nowZdt.year
        }
        val matchesVehicle = budget.vehicleId == null || item.vehicleId == budget.vehicleId
        val matchesCategory = budget.category == null || item.category == budget.category
        inPeriod && matchesVehicle && matchesCategory
      }

      val spent = matching.sumOf { it.amount }
      val limit = budget.limitAmount.coerceAtLeast(0.0)
      val remaining = (limit - spent).coerceAtLeast(0.0)
      val progressRatio = if (limit > 0.0) (spent / limit).toFloat().coerceAtLeast(0f) else 0f
      val percentUsed = if (limit > 0.0) ((spent / limit) * 100.0).roundToInt().coerceAtLeast(0) else 0
      val status = when {
        limit > 0.0 && spent >= limit -> BudgetAlertStatus.EXCEEDED_100
        limit > 0.0 && spent >= limit * 0.80 -> BudgetAlertStatus.APPROACHING_80
        else -> BudgetAlertStatus.ON_TRACK
      }

      BudgetEvaluation(
        budget = budget,
        vehicleName = budget.vehicleId?.let { vehicleTitles[it] },
        spentAmount = spent,
        remainingAmount = remaining,
        progressRatio = progressRatio,
        percentUsed = percentUsed,
        status = status,
        periodKey = periodKey,
      )
    }
  }
}
