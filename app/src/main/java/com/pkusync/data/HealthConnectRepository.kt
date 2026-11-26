package com.pkusync.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.MealType
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.pkusync.domain.DataSourceType
import com.pkusync.domain.FoodClassification
import com.pkusync.domain.FoodItemEntry
import com.pkusync.domain.MealSlot
import java.time.LocalDate
import java.time.ZoneId

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

class HealthConnectRepository(private val context: Context) {

    companion object {
        const val MFP_PACKAGE_NAME = "com.myfitnesspal.android"
        private val GENERIC_MEAL_LABELS = setOf(
            "breakfast",
            "lunch",
            "dinner",
            "snack",
            "snacks",
            "other",
            "unknown",
            "meal"
        )
    }

    fun getAvailability(): HealthConnectAvailability {
        return when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    private fun clientOrNull(): HealthConnectClient? {
        return if (getAvailability() == HealthConnectAvailability.AVAILABLE) {
            HealthConnectClient.getOrCreate(context)
        } else {
            null
        }
    }

    fun nutritionReadPermission(): String =
        HealthPermission.getReadPermission(NutritionRecord::class)

    fun getRequestedPermissions(): Set<String> {
        val permissions = mutableSetOf(nutritionReadPermission())
        val client = clientOrNull()
        if (client != null) {
            val bgStatus = client.features.getFeatureStatus(
                HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND
            )
            if (bgStatus == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE) {
                permissions.add(HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND)
            }
        }
        return permissions
    }

    suspend fun hasNutritionPermission(): Boolean {
        val client = clientOrNull() ?: return false
        return try {
            val granted = client.permissionController.getGrantedPermissions()
            nutritionReadPermission() in granted
        } catch (_: Exception) {
            false
        }
    }

    suspend fun hasBackgroundReadPermission(): Boolean {
        val client = clientOrNull() ?: return false
        return try {
            val granted = client.permissionController.getGrantedPermissions()
            HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND in granted
        } catch (_: Exception) {
            false
        }
    }

    suspend fun readFoodItemsForRange(
        startDate: LocalDate,
        endDate: LocalDate,
        filterMfpPackageOnly: Boolean = false
    ): Map<LocalDate, List<FoodItemEntry>> {
        val client = clientOrNull() ?: return emptyMap()
        val zone = ZoneId.systemDefault()
        val startInstant = startDate.atStartOfDay(zone).toInstant()
        val endInstant = endDate.plusDays(1).atStartOfDay(zone).toInstant()

        val request = ReadRecordsRequest(
            recordType = NutritionRecord::class,
            timeRangeFilter = TimeRangeFilter.between(startInstant, endInstant)
        )

        val response = client.readRecords(request)
        val grouped = mutableMapOf<LocalDate, MutableList<FoodItemEntry>>()

        response.records.forEachIndexed { index, record ->
            if (filterMfpPackageOnly && record.metadata.dataOrigin.packageName != MFP_PACKAGE_NAME) {
                return@forEachIndexed
            }
            val protein = record.protein?.inGrams ?: 0.0
            val calories = record.energy?.inKilocalories ?: 0.0
            if (protein <= 0.0 && calories <= 0.0) {
                return@forEachIndexed
            }

            val recordDate = record.startTime.atZone(zone).toLocalDate()
            val slot = mapMealType(record.mealType)
            val rawName = record.name?.trim().orEmpty()
            val isGenericOrBlank = rawName.isBlank() || rawName.lowercase() in GENERIC_MEAL_LABELS
            val displayName = if (isGenericOrBlank) slot.displayName else rawName

            val entry = FoodItemEntry(
                id = record.metadata.id.ifBlank { "hc_${recordDate}_${index}" },
                name = displayName,
                mealSlot = slot,
                proteinGrams = protein,
                calories = calories,
                classification = if (slot.isSubstituteSlot) {
                    FoodClassification.SUBSTITUTE
                } else {
                    FoodClassification.NATURAL
                },
                source = DataSourceType.HEALTH_CONNECT,
                isAggregatedMealSummary = isGenericOrBlank
            )
            grouped.getOrPut(recordDate) { mutableListOf() }.add(entry)
        }

        return grouped
    }

    private fun mapMealType(mealType: Int): MealSlot = when (mealType) {
        MealType.MEAL_TYPE_BREAKFAST -> MealSlot.BREAKFAST
        MealType.MEAL_TYPE_LUNCH -> MealSlot.LUNCH
        MealType.MEAL_TYPE_DINNER -> MealSlot.DINNER
        MealType.MEAL_TYPE_SNACK -> MealSlot.SNACKS
        else -> MealSlot.PKU_SUBSTITUTES // MFP maps custom 5th/6th meal slots to MEAL_TYPE_UNKNOWN
    }
}
