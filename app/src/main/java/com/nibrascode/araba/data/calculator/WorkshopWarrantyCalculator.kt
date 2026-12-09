package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.PartWarranty
import com.nibrascode.araba.core.model.PartWarrantyEvaluation
import com.nibrascode.araba.core.model.WarrantyStatus
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

object WorkshopWarrantyCalculator {

  fun evaluate(
    warranty: PartWarranty,
    currentVehicleOdometerKm: Int?,
    nowMillis: Long = System.currentTimeMillis(),
  ): PartWarrantyEvaluation {
    val daysRemaining = warranty.expiresAtMillis?.let { exp ->
      val diff = exp - nowMillis
      ceil(diff.toDouble() / TimeUnit.DAYS.toMillis(1).toDouble()).toInt()
    }
    val kmRemaining = if (warranty.expiresOdometerKm != null && currentVehicleOdometerKm != null) {
      warranty.expiresOdometerKm - currentVehicleOdometerKm
    } else null

    val isExpiredByDate = daysRemaining != null && daysRemaining < 0
    val isExpiredByKm = kmRemaining != null && kmRemaining <= 0
    val isExpiringSoonByDate = daysRemaining != null && daysRemaining in 0..30
    val isExpiringSoonByKm = kmRemaining != null && kmRemaining in 1..1_500

    val status = when {
      isExpiredByDate || isExpiredByKm -> WarrantyStatus.EXPIRED
      isExpiringSoonByDate || isExpiringSoonByKm -> WarrantyStatus.EXPIRING_SOON
      else -> WarrantyStatus.ACTIVE
    }

    return PartWarrantyEvaluation(
      warranty = warranty,
      status = status,
      daysRemaining = daysRemaining,
      kmRemaining = kmRemaining,
    )
  }

  fun evaluateDueMilestone(
    evaluation: PartWarrantyEvaluation,
  ): Int? {
    val last = evaluation.warranty.lastNotifiedMilestoneDays
    val km = evaluation.kmRemaining
    if (km != null && km <= 0 && (last == null || last != -1)) {
      return -1
    }
    val days = evaluation.daysRemaining ?: return null
    val milestone = when {
      days <= 0 -> 0
      days <= 7 -> 7
      days <= 30 -> 30
      else -> return null
    }
    if (last != null && last <= milestone && last >= 0) return null
    return milestone
  }
}
