package uk.pku.exchangepku.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodProductDao {
    @Query("SELECT COUNT(*) FROM food_products WHERE deletedAtEpochMs IS NULL")
    suspend fun countActive(): Int

    @Query("SELECT * FROM food_products WHERE id = :id AND deletedAtEpochMs IS NULL LIMIT 1")
    suspend fun getById(id: String): FoodProductEntity?

    @Query("SELECT * FROM food_products WHERE barcode = :barcode AND deletedAtEpochMs IS NULL LIMIT 1")
    suspend fun getByBarcode(barcode: String): FoodProductEntity?

    @Query(
        """
        SELECT * FROM food_products
        WHERE deletedAtEpochMs IS NULL
          AND (
            name LIKE '%' || :query || '%'
            OR brand LIKE '%' || :query || '%'
            OR searchKeywords LIKE '%' || :query || '%'
          )
        ORDER BY isFavorite DESC, lastUsedEpochMs DESC, name ASC
        LIMIT :limit
        """
    )
    suspend fun search(query: String, limit: Int = 40): List<FoodProductEntity>

    @Query(
        """
        SELECT * FROM food_products
        WHERE deletedAtEpochMs IS NULL AND category = :category
        ORDER BY isFavorite DESC, lastUsedEpochMs DESC, name ASC
        """
    )
    suspend fun getByCategory(category: String): List<FoodProductEntity>

    @Query(
        """
        SELECT * FROM food_products
        WHERE deletedAtEpochMs IS NULL
        ORDER BY isFavorite DESC, lastUsedEpochMs DESC, name ASC
        LIMIT :limit
        """
    )
    suspend fun getRecentAndPopular(limit: Int = 40): List<FoodProductEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<FoodProductEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: FoodProductEntity)

    @Query("UPDATE food_products SET lastUsedEpochMs = :timestampMs WHERE id = :id")
    suspend fun markUsed(id: String, timestampMs: Long)

    @Query("SELECT * FROM food_products WHERE deletedAtEpochMs IS NULL")
    suspend fun getAllActive(): List<FoodProductEntity>
}

@Dao
interface DiaryEntryDao {
    @Query(
        """
        SELECT * FROM diary_entries
        WHERE dateIso = :dateIso AND deletedAtEpochMs IS NULL
        ORDER BY updatedAtEpochMs ASC
        """
    )
    fun observeForDate(dateIso: String): Flow<List<DiaryEntryEntity>>

    @Query(
        """
        SELECT * FROM diary_entries
        WHERE dateIso BETWEEN :startDateIso AND :endDateIso AND deletedAtEpochMs IS NULL
        ORDER BY dateIso DESC, updatedAtEpochMs ASC
        """
    )
    fun observeForDateRange(startDateIso: String, endDateIso: String): Flow<List<DiaryEntryEntity>>

    @Query(
        """
        SELECT * FROM diary_entries
        WHERE dateIso BETWEEN :startDateIso AND :endDateIso AND deletedAtEpochMs IS NULL
        ORDER BY dateIso ASC, updatedAtEpochMs ASC
        """
    )
    suspend fun getForDateRange(startDateIso: String, endDateIso: String): List<DiaryEntryEntity>

    @Query("SELECT * FROM diary_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DiaryEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DiaryEntryEntity)

    @Query("UPDATE diary_entries SET deletedAtEpochMs = :nowMs, updatedAtEpochMs = :nowMs WHERE id = :id")
    suspend fun softDelete(id: String, nowMs: Long)

    @Query("SELECT * FROM diary_entries WHERE deletedAtEpochMs IS NULL")
    suspend fun getAllActive(): List<DiaryEntryEntity>
}

@Dao
interface BloodPheDao {
    @Query("SELECT * FROM blood_phe_records WHERE deletedAtEpochMs IS NULL ORDER BY sampleDateIso DESC")
    fun observeAll(): Flow<List<BloodPheRecordEntity>>

    @Query("SELECT * FROM blood_phe_records WHERE deletedAtEpochMs IS NULL ORDER BY sampleDateIso ASC")
    suspend fun getAllChronological(): List<BloodPheRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: BloodPheRecordEntity)

    @Query("UPDATE blood_phe_records SET deletedAtEpochMs = :nowMs, updatedAtEpochMs = :nowMs WHERE id = :id")
    suspend fun softDelete(id: String, nowMs: Long)
}

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipes WHERE deletedAtEpochMs IS NULL ORDER BY name ASC")
    fun observeRecipes(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipe_ingredients WHERE recipeId = :recipeId AND deletedAtEpochMs IS NULL")
    suspend fun getIngredientsForRecipe(recipeId: String): List<RecipeIngredientEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecipe(recipe: RecipeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIngredients(ingredients: List<RecipeIngredientEntity>)

    @Query("UPDATE recipes SET deletedAtEpochMs = :nowMs, updatedAtEpochMs = :nowMs WHERE id = :id")
    suspend fun softDeleteRecipe(id: String, nowMs: Long)
}

@Dao
interface SubstituteScheduleDao {
    @Query("SELECT * FROM substitute_schedules WHERE deletedAtEpochMs IS NULL ORDER BY hourOfDay ASC, minuteOfHour ASC")
    fun observeSchedules(): Flow<List<SubstituteScheduleEntity>>

    @Query("SELECT * FROM substitute_dose_logs WHERE dateIso = :dateIso AND deletedAtEpochMs IS NULL")
    fun observeLogsForDate(dateIso: String): Flow<List<SubstituteDoseLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule(schedule: SubstituteScheduleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDoseLog(log: SubstituteDoseLogEntity)

    @Query("UPDATE substitute_schedules SET deletedAtEpochMs = :nowMs, updatedAtEpochMs = :nowMs WHERE id = :id")
    suspend fun softDeleteSchedule(id: String, nowMs: Long)
}
