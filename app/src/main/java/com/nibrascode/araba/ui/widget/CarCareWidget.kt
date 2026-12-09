package com.nibrascode.araba.ui.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.nibrascode.araba.MainActivity
import com.nibrascode.araba.core.database.CarCareDatabase
import com.nibrascode.araba.core.database.toDomain
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.i18n.AppStrings
import com.nibrascode.araba.core.i18n.FormattingUtils
import com.nibrascode.araba.core.i18n.StringsEn
import com.nibrascode.araba.core.i18n.stringsForLanguage
import com.nibrascode.araba.core.model.HealthState
import com.nibrascode.araba.data.calculator.VehicleHealthCalculator
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CarCareWidgetEntryPoint {
  fun database(): CarCareDatabase
  fun preferencesRepository(): UserPreferencesRepository
}

data class CarCareWidgetSnapshot(
  val vehicleTitle: String,
  val plate: String,
  val odometerLabel: String,
  val healthLabel: String,
  val nextDueLabel: String,
  val hasVehicle: Boolean,
  val strings: AppStrings,
)

class CarCareWidget : GlanceAppWidget() {

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val snapshot = loadSnapshot(context)
    provideContent {
      GlanceTheme {
        CarCareWidgetContent(snapshot)
      }
    }
  }

  private suspend fun loadSnapshot(context: Context): CarCareWidgetSnapshot = withContext(Dispatchers.IO) {
    runCatching {
      val entryPoint = EntryPointAccessors.fromApplication(
        context.applicationContext,
        CarCareWidgetEntryPoint::class.java,
      )
      val db = entryPoint.database()
      val prefs = entryPoint.preferencesRepository().preferences.first()
      val strings = stringsForLanguage(prefs.language)

      val activeVehicles = db.vehicleDao().observeActiveVehicles().first().map { it.toDomain() }
      val vehicle = activeVehicles.firstOrNull { it.id == prefs.selectedVehicleId }
        ?: activeVehicles.firstOrNull { it.isPrimary }
        ?: activeVehicles.firstOrNull()

      if (vehicle == null) {
        return@runCatching CarCareWidgetSnapshot(
          vehicleTitle = strings.appName,
          plate = "",
          odometerLabel = strings.dashboardEmptyTitle,
          healthLabel = strings.dashboardAddFirstVehicle,
          nextDueLabel = "",
          hasVehicle = false,
          strings = strings,
        )
      }

      val schedules = db.maintenanceDao().observeSchedulesForVehicle(vehicle.id).first().map { it.toDomain() }
      val records = db.maintenanceDao().observeRecordsForVehicle(vehicle.id).first().map { it.toDomain() }
      val tires = db.tireDao().observeForVehicle(vehicle.id).first().map { it.toDomain() }
      val docs = db.documentDao().observeForVehicle(vehicle.id).first().map { it.toDomain() }
      val reminders = db.reminderDao().observeForVehicle(vehicle.id).first().map { it.toDomain() }

      val health = VehicleHealthCalculator.evaluate(vehicle, schedules, records, tires, docs)
      val nextReminder = reminders.firstOrNull { it.status.key == "active" }?.title

      CarCareWidgetSnapshot(
        vehicleTitle = "${vehicle.displayTitle} (${vehicle.modelYear})",
        plate = vehicle.registrationPlate,
        odometerLabel = FormattingUtils.formatDistance(
          km = vehicle.currentOdometerKm,
          distanceUnit = prefs.distanceUnit,
          kmLabel = strings.unitKm,
          milesLabel = strings.unitMi,
          numeralStyle = prefs.numeralStyle,
        ),
        healthLabel = "${strings.healthTitle}: ${strings.healthStateLabel(health.overallState)}",
        nextDueLabel = nextReminder ?: when (health.overallState) {
          HealthState.UNKNOWN -> strings.healthDetailNoRecords
          else -> strings.navServices
        },
        hasVehicle = true,
        strings = strings,
      )
    }.getOrElse {
      CarCareWidgetSnapshot(
        vehicleTitle = StringsEn.appName,
        plate = "",
        odometerLabel = StringsEn.dashboardEmptyTitle,
        healthLabel = StringsEn.healthStateUnknown,
        nextDueLabel = "",
        hasVehicle = false,
        strings = StringsEn,
      )
    }
  }
}

private val RouteParamKey = ActionParameters.Key<String>("open_route")

@Composable
private fun CarCareWidgetContent(snapshot: CarCareWidgetSnapshot) {
  Column(
    modifier = GlanceModifier
      .fillMaxSize()
      .background(GlanceTheme.colors.surface)
      .cornerRadius(16.dp)
      .padding(12.dp)
      .clickable(actionStartActivity<MainActivity>()),
    verticalAlignment = Alignment.Top,
  ) {
    Row(
      modifier = GlanceModifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = GlanceModifier.defaultWeight()) {
        Text(
          text = snapshot.vehicleTitle,
          style = TextStyle(
            color = GlanceTheme.colors.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
          ),
          maxLines = 1,
        )
        if (snapshot.plate.isNotBlank()) {
          Text(
            text = snapshot.plate,
            style = TextStyle(
              color = GlanceTheme.colors.onSurfaceVariant,
              fontSize = 11.sp,
            ),
            maxLines = 1,
          )
        }
      }
      Text(
        text = "↻",
        style = TextStyle(
          color = GlanceTheme.colors.primary,
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
        ),
        modifier = GlanceModifier
          .padding(horizontal = 6.dp, vertical = 2.dp)
          .clickable(actionRunCallback<RefreshCarCareWidgetAction>()),
      )
    }

    Spacer(modifier = GlanceModifier.height(6.dp))

    Text(
      text = snapshot.odometerLabel,
      style = TextStyle(
        color = GlanceTheme.colors.primary,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
      ),
      maxLines = 1,
    )

    Text(
      text = snapshot.healthLabel,
      style = TextStyle(
        color = GlanceTheme.colors.onSurface,
        fontSize = 12.sp,
      ),
      maxLines = 1,
    )

    if (snapshot.nextDueLabel.isNotBlank()) {
      Text(
        text = snapshot.nextDueLabel,
        style = TextStyle(
          color = GlanceTheme.colors.onSurfaceVariant,
          fontSize = 11.sp,
        ),
        maxLines = 1,
      )
    }

    Spacer(modifier = GlanceModifier.defaultWeight())

    Row(
      modifier = GlanceModifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      androidx.glance.Button(
        text = snapshot.strings.fuelAddLogBtn,
        onClick = actionStartActivity<MainActivity>(
          actionParametersOf(RouteParamKey to "fuel"),
        ),
        modifier = GlanceModifier.defaultWeight(),
      )
      Spacer(modifier = GlanceModifier.width(8.dp))
      androidx.glance.Button(
        text = "SOS",
        onClick = actionStartActivity<MainActivity>(
          actionParametersOf(RouteParamKey to "sos"),
        ),
      )
    }
  }
}

class RefreshCarCareWidgetAction : ActionCallback {
  override suspend fun onAction(
    context: Context,
    glanceId: GlanceId,
    parameters: ActionParameters,
  ) {
    CarCareWidget().update(context, glanceId)
  }
}

object WidgetUpdater {
  suspend fun refreshAll(context: Context) {
    runCatching {
      CarCareWidget().updateAll(context.applicationContext)
    }
  }

  fun requestPin(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val appWidgetManager = AppWidgetManager.getInstance(context) ?: return false
    if (!appWidgetManager.isRequestPinAppWidgetSupported) return false
    val provider = ComponentName(context, CarCareWidgetReceiver::class.java)
    return appWidgetManager.requestPinAppWidget(provider, null, null)
  }
}
