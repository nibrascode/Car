package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.BudgetAlertStatus
import com.nibrascode.araba.core.model.BudgetEvaluation
import com.nibrascode.araba.core.model.BudgetPeriod
import com.nibrascode.araba.core.model.ExpenseCategory
import com.nibrascode.araba.core.model.UnifiedExpenseItem
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

data class ExpenseInsightsSummary(
  val monthlyAverageSpend: Double = 0.0,
  val activeMonthsCount: Int = 0,
  val topCategory: ExpenseCategory? = null,
  val topCategoryAmount: Double = 0.0,
  val topCategorySharePercent: Int = 0,
  val costPerKm: Double? = null,
  val loggedDistanceKm: Int = 0,
)

object ExpenseInsightsCalculator {

  fun compute(
    items: List<UnifiedExpenseItem>,
    tripsDistanceKm: Int = 0,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): ExpenseInsightsSummary {
    if (items.isEmpty()) {
      return ExpenseInsightsSummary(loggedDistanceKm = tripsDistanceKm)
    }
    val total = items.sumOf { it.amount }
    val distinctMonths = items.map {
      val zdt = Instant.ofEpochMilli(it.dateMillis).atZone(zoneId)
      YearMonth.of(zdt.year, zdt.monthValue)
    }.distinct().size.coerceAtLeast(1)

    val byCat = items.groupBy { it.category }
      .mapValues { (_, list) -> list.sumOf { it.amount } }
    val topEntry = byCat.maxByOrNull { it.value }
    val topShare = if (topEntry != null && total > 0.0) {
      ((topEntry.value / total) * 100.0).roundToInt().coerceIn(0, 100)
    } else 0

    val odoValues = items.mapNotNull { it.odometerKm }.filter { it > 0 }
    val odoSpan = if (odoValues.size >= 2) (odoValues.max() - odoValues.min()).coerceAtLeast(0) else 0
    val distanceKm = maxOf(odoSpan, tripsDistanceKm)
    val costPerKm = if (distanceKm > 0 && total > 0.0) total / distanceKm.toDouble() else null

    return ExpenseInsightsSummary(
      monthlyAverageSpend = total / distinctMonths.toDouble(),
      activeMonthsCount = distinctMonths,
      topCategory = topEntry?.key,
      topCategoryAmount = topEntry?.value ?: 0.0,
      topCategorySharePercent = topShare,
      costPerKm = costPerKm,
      loggedDistanceKm = distanceKm,
    )
  }

  fun isBudgetPaceOverrun(
    evaluation: BudgetEvaluation,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): Boolean {
    if (evaluation.status == BudgetAlertStatus.EXCEEDED_100) return false
    val limit = evaluation.budget.limitAmount
    if (limit <= 0.0 || evaluation.spentAmount <= 0.0) return false

    val nowZdt = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
    val (elapsedDays, totalDays) = when (evaluation.budget.period) {
      BudgetPeriod.MONTHLY -> {
        val len = YearMonth.of(nowZdt.year, nowZdt.monthValue).lengthOfMonth()
        nowZdt.dayOfMonth.coerceAtLeast(1) to len
      }
      BudgetPeriod.YEARLY -> {
        val len = if (nowZdt.toLocalDate().isLeapYear) 366 else 365
        nowZdt.dayOfYear.coerceAtLeast(1) to len
      }
    }
    if (elapsedDays < 2) return false
    val projectedEndSpend = (evaluation.spentAmount / elapsedDays.toDouble()) * totalDays.toDouble()
    return projectedEndSpend > limit * 1.10
  }
}
