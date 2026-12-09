package com.nibrascode.araba.data.calculator

import com.nibrascode.araba.core.model.EvChargingSession
import com.nibrascode.araba.core.model.ExpenseCategory
import com.nibrascode.araba.core.model.ExpenseRecord
import com.nibrascode.araba.core.model.FuelLog
import com.nibrascode.araba.core.model.MaintenanceRecord
import com.nibrascode.araba.core.model.PartWarranty
import com.nibrascode.araba.core.model.RepairRecord
import com.nibrascode.araba.core.model.TireRecord
import com.nibrascode.araba.core.model.TrafficFineAndClaim
import com.nibrascode.araba.core.model.UnifiedExpenseItem
import com.nibrascode.araba.core.model.Vehicle
import com.nibrascode.araba.core.model.ViolationRecordStatus
import com.nibrascode.araba.core.model.ViolationRecordType

object ExpenseAggregator {

  fun buildUnifiedFeed(
    vehicles: List<Vehicle>,
    fuelLogs: List<FuelLog>,
    maintenanceRecords: List<MaintenanceRecord>,
    repairRecords: List<RepairRecord>,
    tireRecords: List<TireRecord>,
    manualExpenses: List<ExpenseRecord>,
    evChargingSessions: List<EvChargingSession> = emptyList(),
    finesAndClaims: List<TrafficFineAndClaim> = emptyList(),
    partWarranties: List<PartWarranty> = emptyList(),
  ): List<UnifiedExpenseItem> {
    val vehicleNames = vehicles.associate { it.id to it.displayTitle }
    val items = mutableListOf<UnifiedExpenseItem>()

    for (f in fuelLogs) {
      if (f.totalAmount > 0.0) {
        items += UnifiedExpenseItem(
          sourceId = f.id,
          sourceType = "fuel",
          vehicleId = f.vehicleId,
          vehicleName = vehicleNames[f.vehicleId].orEmpty(),
          category = ExpenseCategory.FUEL,
          title = f.station.ifBlank { ExpenseCategory.FUEL.key },
          amount = f.totalAmount,
          currency = f.currency,
          dateMillis = f.dateMillis,
          odometerKm = f.odometerKm,
        )
      }
    }

    for (ev in evChargingSessions) {
      if (ev.totalCost > 0.0) {
        items += UnifiedExpenseItem(
          sourceId = ev.id,
          sourceType = "ev_charging",
          vehicleId = ev.vehicleId,
          vehicleName = vehicleNames[ev.vehicleId].orEmpty(),
          category = ExpenseCategory.FUEL,
          title = ev.stationName.ifBlank { "EV • ${ev.energyKwh} kWh" },
          amount = ev.totalCost,
          currency = ev.currency,
          dateMillis = ev.dateMillis,
          odometerKm = ev.odometerKm,
        )
      }
    }

    for (m in maintenanceRecords) {
      if (m.cost > 0.0) {
        items += UnifiedExpenseItem(
          sourceId = m.id,
          sourceType = "maintenance",
          vehicleId = m.vehicleId,
          vehicleName = vehicleNames[m.vehicleId].orEmpty(),
          category = ExpenseCategory.MAINTENANCE,
          title = m.customTitle.ifBlank { m.itemType.key },
          amount = m.cost,
          currency = m.currency,
          dateMillis = m.serviceDateMillis,
          odometerKm = m.odometerKm,
        )
      }
    }

    for (r in repairRecords) {
      if (r.totalCost > 0.0) {
        items += UnifiedExpenseItem(
          sourceId = r.id,
          sourceType = "repair",
          vehicleId = r.vehicleId,
          vehicleName = vehicleNames[r.vehicleId].orEmpty(),
          category = ExpenseCategory.REPAIRS,
          title = r.problemDescription,
          amount = r.totalCost,
          currency = r.currency,
          dateMillis = r.dateMillis,
          odometerKm = r.odometerKm,
        )
      }
    }

    for (t in tireRecords) {
      if (t.cost > 0.0) {
        items += UnifiedExpenseItem(
          sourceId = t.id,
          sourceType = "tire",
          vehicleId = t.vehicleId,
          vehicleName = vehicleNames[t.vehicleId].orEmpty(),
          category = ExpenseCategory.MAINTENANCE,
          title = listOf(t.brand, t.model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { t.actionType.key },
          amount = t.cost,
          currency = t.currency,
          dateMillis = t.dateMillis,
          odometerKm = t.odometerKm,
        )
      }
    }

    for (e in manualExpenses) {
      items += UnifiedExpenseItem(
        sourceId = e.id,
        sourceType = "expense",
        vehicleId = e.vehicleId,
        vehicleName = vehicleNames[e.vehicleId].orEmpty(),
        category = e.category,
        title = e.title,
        amount = e.amount,
        currency = e.currency,
        dateMillis = e.dateMillis,
        odometerKm = e.odometerKm,
      )
    }

    for (fc in finesAndClaims) {
      if (fc.amount > 0.0 && fc.status != ViolationRecordStatus.DISPUTED) {
        val cat = when (fc.recordType) {
          ViolationRecordType.TOLL_FEE -> ExpenseCategory.PARKING
          ViolationRecordType.INSURANCE_CLAIM -> ExpenseCategory.INSURANCE
          ViolationRecordType.TRAFFIC_FINE -> ExpenseCategory.OTHER
        }
        items += UnifiedExpenseItem(
          sourceId = fc.id,
          sourceType = "fine_claim",
          vehicleId = fc.vehicleId,
          vehicleName = vehicleNames[fc.vehicleId].orEmpty(),
          category = cat,
          title = fc.title,
          amount = fc.amount,
          currency = fc.currency,
          dateMillis = fc.issueDateMillis,
          odometerKm = null,
        )
      }
    }

    for (pw in partWarranties) {
      if (pw.cost > 0.0) {
        items += UnifiedExpenseItem(
          sourceId = pw.id,
          sourceType = "warranty",
          vehicleId = pw.vehicleId,
          vehicleName = vehicleNames[pw.vehicleId].orEmpty(),
          category = ExpenseCategory.MAINTENANCE,
          title = pw.partName,
          amount = pw.cost,
          currency = pw.currency,
          dateMillis = pw.installedAtMillis,
          odometerKm = pw.installedOdometerKm,
        )
      }
    }

    return items.sortedByDescending { it.dateMillis }
  }
}
