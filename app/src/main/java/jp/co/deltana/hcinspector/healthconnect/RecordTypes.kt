@file:OptIn(ExperimentalMindfulnessSessionApi::class)

package jp.co.deltana.hcinspector.healthconnect

import androidx.annotation.StringRes
import androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BasalBodyTemperatureRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.BodyWaterMassRecord
import androidx.health.connect.client.records.BoneMassRecord
import androidx.health.connect.client.records.CervicalMucusRecord
import androidx.health.connect.client.records.CyclingPedalingCadenceRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.IntermenstrualBleedingRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.MenstruationFlowRecord
import androidx.health.connect.client.records.MenstruationPeriodRecord
import androidx.health.connect.client.records.MindfulnessSessionRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.OvulationTestRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.PlannedExerciseSessionRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SexualActivityRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsCadenceRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.WheelchairPushesRecord
import jp.co.deltana.hcinspector.R
import kotlin.reflect.KClass

enum class RecordCategory(@param:StringRes val labelRes: Int) {
    ACTIVITY(R.string.category_activity),
    BODY(R.string.category_body),
    VITALS(R.string.category_vitals),
    SLEEP(R.string.category_sleep),
    NUTRITION(R.string.category_nutrition),
    CYCLE(R.string.category_cycle),
    WELLNESS(R.string.category_wellness),
}

data class RecordType(
    val kClass: KClass<out Record>,
    val category: RecordCategory,
    val isExperimental: Boolean = false,
) {
    val displayName: String = kClass.simpleName!!.removeSuffix("Record")
    val readPermission: String = HealthPermission.getReadPermission(kClass)
}

/**
 * Static catalog of every Record type exposed by connect-client 1.1.0.
 * The SDK has no public API to enumerate all types, so the list is maintained here.
 */
object RecordTypes {

    val all: List<RecordType> = listOf(
        // Activity
        RecordType(ActiveCaloriesBurnedRecord::class, RecordCategory.ACTIVITY),
        RecordType(CyclingPedalingCadenceRecord::class, RecordCategory.ACTIVITY),
        RecordType(DistanceRecord::class, RecordCategory.ACTIVITY),
        RecordType(ElevationGainedRecord::class, RecordCategory.ACTIVITY),
        RecordType(ExerciseSessionRecord::class, RecordCategory.ACTIVITY),
        RecordType(FloorsClimbedRecord::class, RecordCategory.ACTIVITY),
        RecordType(PlannedExerciseSessionRecord::class, RecordCategory.ACTIVITY),
        RecordType(PowerRecord::class, RecordCategory.ACTIVITY),
        RecordType(SpeedRecord::class, RecordCategory.ACTIVITY),
        RecordType(StepsCadenceRecord::class, RecordCategory.ACTIVITY),
        RecordType(StepsRecord::class, RecordCategory.ACTIVITY),
        RecordType(TotalCaloriesBurnedRecord::class, RecordCategory.ACTIVITY),
        RecordType(Vo2MaxRecord::class, RecordCategory.ACTIVITY),
        RecordType(WheelchairPushesRecord::class, RecordCategory.ACTIVITY),
        // Body measurements
        RecordType(BasalMetabolicRateRecord::class, RecordCategory.BODY),
        RecordType(BodyFatRecord::class, RecordCategory.BODY),
        RecordType(BodyWaterMassRecord::class, RecordCategory.BODY),
        RecordType(BoneMassRecord::class, RecordCategory.BODY),
        RecordType(HeightRecord::class, RecordCategory.BODY),
        RecordType(LeanBodyMassRecord::class, RecordCategory.BODY),
        RecordType(WeightRecord::class, RecordCategory.BODY),
        // Vitals
        RecordType(BasalBodyTemperatureRecord::class, RecordCategory.VITALS),
        RecordType(BloodGlucoseRecord::class, RecordCategory.VITALS),
        RecordType(BloodPressureRecord::class, RecordCategory.VITALS),
        RecordType(BodyTemperatureRecord::class, RecordCategory.VITALS),
        RecordType(HeartRateRecord::class, RecordCategory.VITALS),
        RecordType(HeartRateVariabilityRmssdRecord::class, RecordCategory.VITALS),
        RecordType(OxygenSaturationRecord::class, RecordCategory.VITALS),
        RecordType(RespiratoryRateRecord::class, RecordCategory.VITALS),
        RecordType(RestingHeartRateRecord::class, RecordCategory.VITALS),
        RecordType(SkinTemperatureRecord::class, RecordCategory.VITALS),
        // Sleep
        RecordType(SleepSessionRecord::class, RecordCategory.SLEEP),
        // Nutrition
        RecordType(HydrationRecord::class, RecordCategory.NUTRITION),
        RecordType(NutritionRecord::class, RecordCategory.NUTRITION),
        // Cycle tracking
        RecordType(CervicalMucusRecord::class, RecordCategory.CYCLE),
        RecordType(IntermenstrualBleedingRecord::class, RecordCategory.CYCLE),
        RecordType(MenstruationFlowRecord::class, RecordCategory.CYCLE),
        RecordType(MenstruationPeriodRecord::class, RecordCategory.CYCLE),
        RecordType(OvulationTestRecord::class, RecordCategory.CYCLE),
        RecordType(SexualActivityRecord::class, RecordCategory.CYCLE),
        // Wellness
        RecordType(MindfulnessSessionRecord::class, RecordCategory.WELLNESS, isExperimental = true),
    )

    val byCategory: Map<RecordCategory, List<RecordType>> = all.groupBy { it.category }

    private val byName: Map<String, RecordType> = all.associateBy { it.displayName }

    /** Looks up a type by [RecordType.displayName], e.g. from a navigation argument. */
    fun find(name: String): RecordType? = byName[name]

    /** Special permissions not tied to any Record type. */
    const val PERMISSION_READ_HISTORY = "android.permission.health.READ_HEALTH_DATA_HISTORY"
    const val PERMISSION_READ_BACKGROUND = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"

    val allReadPermissions: Set<String> =
        all.map { it.readPermission }.toSet() + PERMISSION_READ_HISTORY + PERMISSION_READ_BACKGROUND
}
