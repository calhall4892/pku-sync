package uk.pku.exchangepku.domain

import kotlinx.serialization.Serializable

/**
 * Pluggable food lookup contract.
 * - Phase 1 (Zero-Cost): Offline Room UK PKU Catalog + Open Food Facts UK API (M2)
 * - Phase 2 (Funded): Drop-in Commercial Barcode API (FatSecret / GS1 Brandbank UK)
 */
data class FoodSearchCandidate(
    val id: String,
    val barcode: String?,
    val name: String,
    val brand: String,
    val providerId: String,
    val catalogItem: CatalogFoodItem,
    val nutritionImageUrl: String? = null,
    val ingredientsText: String? = null
)

interface FoodLookupProvider {
    val providerId: String
    val priority: Int
    suspend fun lookupBarcode(barcode: String): FoodSearchCandidate?
    suspend fun searchByQuery(query: String, limit: Int = 25): List<FoodSearchCandidate>
}

/**
 * Pluggable over-the-air catalog sync contract.
 * - Phase 1 (Zero-Cost): GitHub Pages signed/checksummed JSON manifest (M5)
 * - Phase 2 (Funded): Managed Cloud Catalog API & Dietitian Admin Portal
 */
@Serializable
data class RemoteCatalogManifest(
    val catalogVersion: String,
    val rulesetVersion: String,
    val publishedAtIso: String,
    val catalogUrl: String,
    val catalogSha256: String,
    val rulesUrl: String,
    val rulesSha256: String,
    val changelog: List<String> = emptyList()
)

interface CatalogSyncProvider {
    suspend fun fetchLatestManifest(): RemoteCatalogManifest?
    suspend fun downloadVerifiedPayload(url: String, expectedSha256: String): String?
}

/**
 * Pluggable user data sync contract.
 * - Phase 1 (Local-First): Android SAF JSON Backup / Restore (M4)
 * - Phase 2 (Funded): Supabase UK (eu-west-2) Encrypted Cloud Sync & Carer Mode
 */
sealed class UserSyncResult {
    data class Success(val syncedCount: Int, val syncedAtEpochMs: Long) : UserSyncResult()
    data class Failure(val reason: String) : UserSyncResult()
}

interface UserDataSyncAdapter {
    val isConfigured: Boolean
    suspend fun pushPendingChanges(): UserSyncResult
    suspend fun pullRemoteChanges(sinceEpochMs: Long): UserSyncResult
}
