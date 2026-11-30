package uk.pku.exchangepku.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import uk.pku.exchangepku.domain.CatalogCategory
import uk.pku.exchangepku.domain.UkPkuCatalogLoader

@Database(
    entities = [
        FoodProductEntity::class,
        DiaryEntryEntity::class,
        BloodPheRecordEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        SubstituteScheduleEntity::class,
        SubstituteDoseLogEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class ExchangePkuDatabase : RoomDatabase() {
    abstract fun foodProductDao(): FoodProductDao
    abstract fun diaryEntryDao(): DiaryEntryDao
    abstract fun bloodPheDao(): BloodPheDao
    abstract fun recipeDao(): RecipeDao
    abstract fun substituteScheduleDao(): SubstituteScheduleDao

    companion object {
        @Volatile
        private var INSTANCE: ExchangePkuDatabase? = null

        fun getInstance(context: Context): ExchangePkuDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ExchangePkuDatabase::class.java,
                    "exchangepku.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

object CatalogSeeder {
    suspend fun ensureSeeded(database: ExchangePkuDatabase) {
        val dao = database.foodProductDao()
        if (dao.countActive() > 0) return

        val catalog = UkPkuCatalogLoader.loadDefault()
        val now = System.currentTimeMillis()
        val entities = catalog.items.map { item ->
            val source = when (item.category) {
                CatalogCategory.PROTEIN_SUBSTITUTE,
                CatalogCategory.ACBS_LOW_PROTEIN_FREE,
                CatalogCategory.ACBS_EXCHANGE_EXCEPTION -> "UK_ACBS"
                CatalogCategory.NSPKU_AMBER,
                CatalogCategory.NSPKU_GREEN -> "NSPKU"
                CatalogCategory.PACKAGED_GENERAL -> "UK_CATALOG"
            }
            FoodProductEntity.fromCatalogItem(item = item, source = source, nowMs = now)
        }
        dao.upsertAll(entities)
    }
}
