package uk.pku.exchangepku.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.NutritionRecord

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

/**
 * 2-Way Android Health Connect repository (Write nutrition out + optional Read).
 * Full automatic write-back & optional read merging completes in Milestone 4.
 */
class HealthConnectRepository(private val context: Context) {

    fun getAvailability(): HealthConnectAvailability = when (HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
        else -> HealthConnectAvailability.UNAVAILABLE
    }

    private fun clientOrNull(): HealthConnectClient? =
        if (getAvailability() == HealthConnectAvailability.AVAILABLE) {
            HealthConnectClient.getOrCreate(context)
        } else {
            null
        }

    fun getRequestedPermissions(): Set<String> {
        val perms = mutableSetOf(
            HealthPermission.getWritePermission(NutritionRecord::class),
            HealthPermission.getReadPermission(NutritionRecord::class)
        )
        val client = clientOrNull()
        if (client != null) {
            val bgStatus = client.features.getFeatureStatus(
                HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND
            )
            if (bgStatus == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE) {
                perms.add(HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND)
            }
        }
        return perms
    }

    suspend fun hasWritePermission(): Boolean {
        val client = clientOrNull() ?: return false
        return try {
            HealthPermission.getWritePermission(NutritionRecord::class) in
                client.permissionController.getGrantedPermissions()
        } catch (_: Exception) {
            false
        }
    }

    suspend fun hasReadPermission(): Boolean {
        val client = clientOrNull() ?: return false
        return try {
            HealthPermission.getReadPermission(NutritionRecord::class) in
                client.permissionController.getGrantedPermissions()
        } catch (_: Exception) {
            false
        }
    }
}
