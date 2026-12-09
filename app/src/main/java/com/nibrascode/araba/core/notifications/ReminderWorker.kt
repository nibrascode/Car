package com.nibrascode.araba.core.notifications

import android.Manifest
import com.nibrascode.araba.core.model.AppLanguage
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nibrascode.araba.MainActivity
import com.nibrascode.araba.R
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.i18n.stringsForLanguage
import com.nibrascode.araba.core.model.BudgetAlertStatus
import com.nibrascode.araba.core.model.ViolationRecordStatus
import com.nibrascode.araba.core.model.ViolationRecordType
import com.nibrascode.araba.data.calculator.BudgetEvaluator
import com.nibrascode.araba.data.calculator.DrivingPaceCalculator
import com.nibrascode.araba.data.calculator.ExpenseAggregator
import com.nibrascode.araba.data.calculator.ReminderSchedulerEngine
import com.nibrascode.araba.data.calculator.WorkshopWarrantyCalculator
import com.nibrascode.araba.data.repository.EvChargingRepository
import com.nibrascode.araba.data.repository.ExpenseBudgetRepository
import com.nibrascode.araba.data.repository.ExpenseRepository
import com.nibrascode.araba.data.repository.FuelRepository
import com.nibrascode.araba.data.repository.MaintenanceRepository
import com.nibrascode.araba.data.repository.PartWarrantyRepository
import com.nibrascode.araba.data.repository.ReminderRepository
import com.nibrascode.araba.data.repository.RepairRepository
import com.nibrascode.araba.data.repository.TireRepository
import com.nibrascode.araba.data.repository.TrafficFineRepository
import com.nibrascode.araba.data.repository.TripRepository
import com.nibrascode.araba.data.repository.VehicleRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

@HiltWorker
class ReminderCheckWorker @AssistedInject constructor(
  @Assisted private val appContext: Context,
  @Assisted params: WorkerParameters,
  private val reminderRepository: ReminderRepository,
  private val vehicleRepository: VehicleRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val expenseBudgetRepository: ExpenseBudgetRepository,
  private val fuelRepository: FuelRepository,
  private val maintenanceRepository: MaintenanceRepository,
  private val repairRepository: RepairRepository,
  private val tireRepository: TireRepository,
  private val expenseRepository: ExpenseRepository,
  private val evChargingRepository: EvChargingRepository,
  private val partWarrantyRepository: PartWarrantyRepository,
  private val trafficFineRepository: TrafficFineRepository,
  private val tripRepository: TripRepository,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val prefs = preferencesRepository.preferences.first()
    if (!prefs.notificationsEnabled) return Result.success()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        appContext,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) return Result.success()
    }

    ensureNotificationChannel(appContext, prefs.language.code)
    val strings = stringsForLanguage(prefs.language)
    val vehicleList = vehicleRepository.observeAllVehicles().first()
    val vehicles = vehicleList.associateBy { it.id }
    val reminders = reminderRepository.getAllSnapshot()
    val now = System.currentTimeMillis()

    for (reminder in reminders) {
      val vehicle = vehicles[reminder.vehicleId] ?: continue
      val milestone = ReminderSchedulerEngine.evaluateDueMilestone(
        reminder = reminder,
        currentOdometerKm = vehicle.currentOdometerKm,
        nowMillis = now,
      ) ?: continue

      val subtitle = if (milestone == -1) {
        "${vehicle.displayTitle} • ${strings.reminderMileageReached}"
      } else if (milestone == 0) {
        "${vehicle.displayTitle} • ${strings.reminderDueToday}"
      } else {
        "${vehicle.displayTitle} • ${strings.reminderDaysRemaining.replace("{d}", milestone.toString())}"
      }

      showReminderNotification(
        context = appContext,
        notificationId = (reminder.id % Int.MAX_VALUE).toInt(),
        title = reminder.title,
        text = subtitle,
        openRoute = "reminders",
      )
      reminderRepository.updateMilestoneNotified(reminder.id, milestone)
    }

    val warranties = partWarrantyRepository.getAllSnapshot()
    for (w in warranties) {
      val vehicle = vehicles[w.vehicleId] ?: continue
      val eval = WorkshopWarrantyCalculator.evaluate(
        warranty = w,
        currentVehicleOdometerKm = vehicle.currentOdometerKm,
        nowMillis = now,
      )
      val milestone = WorkshopWarrantyCalculator.evaluateDueMilestone(eval) ?: continue
      val detail = when {
        milestone == -1 -> strings.reminderMileageReached
        milestone == 0 -> strings.warrantyStatusExpired
        else -> strings.reminderDaysRemaining.replace("{d}", milestone.toString())
      }
      showReminderNotification(
        context = appContext,
        notificationId = 200_000 + (w.id % 50_000L).toInt(),
        title = "${strings.warrantyNotifExpiringTitle}: ${w.partName}",
        text = "${vehicle.displayTitle} • $detail",
        openRoute = "workshops",
      )
      partWarrantyRepository.updateMilestoneNotified(w.id, milestone)
    }

    val fines = trafficFineRepository.getAllSnapshot()
    for (f in fines) {
      if (f.status != ViolationRecordStatus.UNPAID && f.status != ViolationRecordStatus.IN_REVIEW) continue
      if (f.recordType == ViolationRecordType.INSURANCE_CLAIM) continue
      val dueMs = f.dueDateMillis ?: continue
      val vehicle = vehicles[f.vehicleId] ?: continue
      val daysRemaining = ceil((dueMs - now).toDouble() / TimeUnit.DAYS.toMillis(1).toDouble()).toInt()
      val milestone = when {
        daysRemaining < 0 -> -1
        daysRemaining == 0 -> 0
        daysRemaining <= 3 -> 3
        else -> null
      } ?: continue
      val last = f.lastNotifiedMilestoneDays
      if (last != null && last <= milestone) continue
      val detail = if (milestone <= 0) {
        strings.reminderDueToday
      } else {
        strings.reminderDaysRemaining.replace("{d}", milestone.toString())
      }
      showReminderNotification(
        context = appContext,
        notificationId = 300_000 + (f.id % 50_000L).toInt(),
        title = "${strings.finesNotifDueTitle}: ${f.title}",
        text = "${vehicle.displayTitle} • $detail",
        openRoute = "fines",
      )
      trafficFineRepository.updateMilestoneNotified(f.id, milestone)
    }

    val allFuel = fuelRepository.observeAll().first()
    val allEv = evChargingRepository.observeAll().first()
    val allTrips = tripRepository.observeAll().first()
    val allSchedules = maintenanceRepository.observeAllSchedules().first()

    for (vehicle in vehicleList.filter { !it.isArchived }) {
      val prediction = DrivingPaceCalculator.compute(
        vehicle = vehicle,
        fuelLogs = allFuel,
        evSessions = allEv,
        trips = allTrips,
        schedules = allSchedules,
        nowMillis = now,
      ) ?: continue
      val etaDays = prediction.estimatedDaysUntilDue ?: continue
      if (etaDays in 1..7) {
        val itemLabel = prediction.soonestCustomTitle.ifBlank {
          prediction.soonestItemType?.let { strings.maintenanceItemLabel(it) } ?: strings.maintTitle
        }
        val remKm = prediction.soonestRemainingKm ?: 0
        showReminderNotification(
          context = appContext,
          notificationId = 400_000 + (vehicle.id % 50_000L).toInt(),
          title = "${strings.paceNotifDueSoonTitle}: ${vehicle.displayTitle}",
          text = "$itemLabel • ~${etaDays}d (${remKm} km)",
          openRoute = "maintenance",
          onlyAlertOnce = true,
        )
      }
    }

    val budgets = expenseBudgetRepository.getAllSnapshot()
    if (budgets.isNotEmpty()) {
      val unifiedExpenses = ExpenseAggregator.buildUnifiedFeed(
        vehicles = vehicleList,
        fuelLogs = allFuel,
        maintenanceRecords = maintenanceRepository.observeAllRecords().first(),
        repairRecords = repairRepository.observeAll().first(),
        tireRecords = tireRepository.observeAll().first(),
        manualExpenses = expenseRepository.observeAll().first(),
        evChargingSessions = allEv,
        finesAndClaims = fines,
        partWarranties = warranties,
      )
      val evaluations = BudgetEvaluator.evaluateAll(
        budgets = budgets,
        expenses = unifiedExpenses,
        vehicles = vehicleList,
        nowMillis = now,
      )
      for (eval in evaluations) {
        val threshold = when {
          eval.status == BudgetAlertStatus.EXCEEDED_100 && eval.budget.alertAt100Percent -> 100
          eval.status == BudgetAlertStatus.APPROACHING_80 && eval.budget.alertAt80Percent -> 80
          else -> null
        } ?: continue

        val alreadyNotified = eval.budget.lastNotifiedPeriodKey == eval.periodKey &&
          (eval.budget.lastNotifiedThreshold ?: 0) >= threshold
        if (alreadyNotified) continue

        val title = if (threshold >= 100) {
          strings.budgetNotifExceededTitle
        } else {
          strings.budgetNotifApproachingTitle
        }
        val scopeName = eval.vehicleName ?: strings.budgetScopeAllVehicles
        val categoryName = eval.budget.category?.let { strings.expenseCategoryLabel(it) }
          ?: strings.budgetScopeAllCategories
        showReminderNotification(
          context = appContext,
          notificationId = 100_000 + (eval.budget.id % 50_000L).toInt(),
          title = title,
          text = "$scopeName • $categoryName (${eval.percentUsed}%)",
          openRoute = "analytics",
        )
        expenseBudgetRepository.markThresholdNotified(eval.budget.id, eval.periodKey, threshold)
      }
    }

    return Result.success()
  }

  companion object {
    const val CHANNEL_ID = "carcare_reminders"

    fun ensureNotificationChannel(context: Context, languageCode: String? = null) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val language = AppLanguage.entries.firstOrNull { it.code == languageCode } ?: AppLanguage.ENGLISH
        val privacyStrings = stringsForLanguage(language).privacy
        val channel = NotificationChannel(
          CHANNEL_ID,
          privacyStrings.notifChannelName,
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          description = privacyStrings.notifChannelDesc
        }
        manager.createNotificationChannel(channel)
      }
    }

    private fun showReminderNotification(
      context: Context,
      notificationId: Int,
      title: String,
      text: String,
      openRoute: String = "reminders",
      onlyAlertOnce: Boolean = false,
    ) {
      val intent = Intent(context, MainActivity::class.java).apply {
        putExtra("open_route", openRoute)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
      val pendingIntent = PendingIntent.getActivity(
        context,
        notificationId,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
      val notification = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_notification)
        .setContentTitle(title)
        .setContentText(text)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setAutoCancel(true)
        .setOnlyAlertOnce(onlyAlertOnce)
        .setContentIntent(pendingIntent)
        .build()

      val canPost = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
      if (!canPost) return
      try {
        NotificationManagerCompat.from(context).notify(notificationId, notification)
      } catch (e: SecurityException) {
        // Permission revoked between the check and the call; reminders stay visible in-app.
      }
    }
  }
}

@Singleton
class ReminderWorkScheduler @Inject constructor() {
  fun schedulePeriodicChecks(context: Context) {
    val periodicRequest = PeriodicWorkRequestBuilder<ReminderCheckWorker>(
      repeatInterval = 12,
      repeatIntervalTimeUnit = TimeUnit.HOURS,
    ).build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
      PERIODIC_WORK_NAME,
      ExistingPeriodicWorkPolicy.KEEP,
      periodicRequest,
    )
  }

  fun triggerImmediateCheck(context: Context) {
    val immediateRequest = OneTimeWorkRequestBuilder<ReminderCheckWorker>().build()
    WorkManager.getInstance(context).enqueueUniqueWork(
      IMMEDIATE_WORK_NAME,
      ExistingWorkPolicy.REPLACE,
      immediateRequest,
    )
  }

  companion object {
    private const val PERIODIC_WORK_NAME = "carcare_periodic_reminders"
    private const val IMMEDIATE_WORK_NAME = "carcare_immediate_reminder_check"
  }
}

class BootCompletedReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
      val scheduler = ReminderWorkScheduler()
      scheduler.schedulePeriodicChecks(context.applicationContext)
      scheduler.triggerImmediateCheck(context.applicationContext)
    }
  }
}
