package uk.pku.exchangepku.data

import uk.pku.exchangepku.data.local.ExchangePkuDatabase
import uk.pku.exchangepku.data.local.FoodProductEntity
import uk.pku.exchangepku.domain.FoodLookupProvider
import uk.pku.exchangepku.domain.FoodSearchCandidate

sealed class BarcodeLookupResult {
    data class Found(val product: FoodProductEntity, val fromLocalCache: Boolean) : BarcodeLookupResult()
    data class NotFound(val barcode: String) : BarcodeLookupResult()
}

/**
 * 3-Tier Local-First Food Lookup Orchestrator:
 * - Tier 1: Instant Offline Room DB (UK ACBS + NSPKU + User Custom + Previously Scanned Cache)
 * - Tier 2: Pluggable Remote Providers ordered by priority (Open Food Facts UK now; funded Commercial API later)
 * - Tier 3: Returns NotFound(barcode) so UI offers ML Kit Nutrition Label OCR or Manual Entry, saving into Tier 1
 */
class FoodLookupRepository(
    private val database: ExchangePkuDatabase,
    private val remoteProviders: List<FoodLookupProvider>
) {

    private val sortedProviders: List<FoodLookupProvider> = remoteProviders.sortedBy { it.priority }

    suspend fun lookupBarcode(rawBarcode: String): BarcodeLookupResult {
        val barcode = rawBarcode.trim().filter { it.isDigit() }
        if (barcode.length < 6) return BarcodeLookupResult.NotFound(rawBarcode)

        // Tier 1: Local Room cache / UK PKU catalog
        database.foodProductDao().getByBarcode(barcode)?.let { cached ->
            return BarcodeLookupResult.Found(cached, fromLocalCache = true)
        }

        // Tier 2: Remote providers (Open Food Facts UK / future Commercial API)
        for (provider in sortedProviders) {
            val candidate = provider.lookupBarcode(barcode) ?: continue
            val entity = cacheCandidate(candidate)
            return BarcodeLookupResult.Found(entity, fromLocalCache = false)
        }

        // Tier 3: Not found -> caller triggers OCR / manual entry bound to this barcode
        return BarcodeLookupResult.NotFound(barcode)
    }

    suspend fun searchOnline(query: String, limit: Int = 20): List<FoodProductEntity> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()

        val merged = mutableListOf<FoodProductEntity>()
        val seenBarcodes = mutableSetOf<String>()

        for (provider in sortedProviders) {
            val hits = provider.searchByQuery(clean, limit)
            for (candidate in hits) {
                val bc = candidate.barcode
                if (bc != null && !seenBarcodes.add(bc)) continue
                val entity = candidate.toEntity()
                merged.add(entity)
            }
            if (merged.size >= limit) break
        }
        return merged.take(limit)
    }

    suspend fun cacheProduct(entity: FoodProductEntity): FoodProductEntity {
        database.foodProductDao().upsert(entity)
        return entity
    }

    private suspend fun cacheCandidate(candidate: FoodSearchCandidate): FoodProductEntity {
        val entity = candidate.toEntity()
        database.foodProductDao().upsert(entity)
        return entity
    }

    private fun FoodSearchCandidate.toEntity(): FoodProductEntity {
        val base = FoodProductEntity.fromCatalogItem(
            item = catalogItem,
            source = providerId
        )
        return base.copy(
            nutritionImageUrl = nutritionImageUrl,
            ingredientsText = ingredientsText
        )
    }
}
