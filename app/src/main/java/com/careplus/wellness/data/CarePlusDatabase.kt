package com.careplus.wellness.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "medicines")
data class MedicineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val prescriptionName: String = "My Prescription",
    val name: String,
    val salt: String = "",
    val usage: String = "",
    val category: String = "General",
    val formType: String = "TABLET", // TABLET, CAPSULE, SYRUP, DROPS, CREAM, INHALER
    val trackStock: Boolean = true,
    val tabletsRemaining: Int = 10,
    val totalTablets: Int = 10,
    val lowStockThreshold: Int = 3,
    val dosePerIntake: Int = 1,
    val scheduleType: String = "DAILY", // DAILY, WEEKLY
    val timesCsv: String = "08:00", // e.g., "08:00,14:00,21:00"
    val weeklyDaysCsv: String = "SUN", // e.g., "MON,WED,FRI" or "SUN"
    val durationDays: Int = 0, // 0 = Ongoing
    val startDateEpochDay: Long = java.time.LocalDate.now().toEpochDay(),
    val mealTiming: String = "After Meal",
    val alertMode: String = "MINIMAL", // MINIMAL, FULL_SCREEN
    val snoozeMinutes: Int = 10,
    val isPaused: Boolean = false,
    val photoPath: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "dose_logs")
data class DoseLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val medicineId: Long,
    val medicineName: String,
    val scheduledDate: String,
    val scheduledTime: String,
    val status: String, // TAKEN, SKIPPED
    val actionTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "water_logs")
data class WaterLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateStr: String,
    val amountMl: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "yoga_sessions")
data class YogaSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val yogaName: String,
    val durationSeconds: Int,
    val dateStr: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "vital_logs")
data class VitalLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String, // BP, SUGAR, WEIGHT, SPO2
    val primaryValue: Double,
    val secondaryValue: Double? = null,
    val unit: String,
    val note: String = "",
    val dateStr: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_learned_medicines")
data class CustomLearnedMedicineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val salt: String,
    val usage: String,
    val category: String,
    val formType: String,
    val stripCount: Int
)

@Dao
interface CarePlusDao {
    @Query("SELECT * FROM medicines ORDER BY isPaused ASC, createdAt DESC")
    fun observeMedicines(): Flow<List<MedicineEntity>>

    @Query("SELECT * FROM medicines")
    suspend fun getAllMedicines(): List<MedicineEntity>

    @Query("SELECT * FROM medicines WHERE id = :id LIMIT 1")
    suspend fun getMedicineById(id: Long): MedicineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedicine(medicine: MedicineEntity): Long

    @Update
    suspend fun updateMedicine(medicine: MedicineEntity)

    @Delete
    suspend fun deleteMedicine(medicine: MedicineEntity)

    @Query("UPDATE medicines SET isPaused = :paused WHERE id = :id")
    suspend fun setMedicinePaused(id: Long, paused: Boolean)

    @Query("UPDATE medicines SET isPaused = :paused WHERE prescriptionName = :rxName")
    suspend fun setPrescriptionPaused(rxName: String, paused: Boolean)

    @Query("DELETE FROM medicines WHERE prescriptionName = :rxName")
    suspend fun deletePrescriptionByName(rxName: String)

    @Query("UPDATE medicines SET tabletsRemaining = MAX(0, tabletsRemaining - :amount) WHERE id = :id AND trackStock = 1")
    suspend fun decrementStock(id: Long, amount: Int)

    @Query("UPDATE medicines SET tabletsRemaining = tabletsRemaining + :amount WHERE id = :id AND trackStock = 1")
    suspend fun incrementStock(id: Long, amount: Int)

    @Query("SELECT * FROM dose_logs WHERE scheduledDate = :dateStr ORDER BY actionTimestamp DESC")
    fun observeDoseLogsForDate(dateStr: String): Flow<List<DoseLogEntity>>

    @Query("SELECT * FROM dose_logs ORDER BY actionTimestamp DESC LIMIT 200")
    fun observeRecentDoseLogs(): Flow<List<DoseLogEntity>>

    @Query("SELECT * FROM dose_logs ORDER BY actionTimestamp DESC LIMIT 300")
    suspend fun getAllDoseLogs(): List<DoseLogEntity>

    @Query("SELECT * FROM dose_logs WHERE medicineId = :medId AND scheduledDate = :dateStr AND scheduledTime = :timeStr LIMIT 1")
    suspend fun findDoseLog(medId: Long, dateStr: String, timeStr: String): DoseLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDoseLog(log: DoseLogEntity): Long

    @Query("DELETE FROM dose_logs WHERE id = :logId")
    suspend fun deleteDoseLogById(logId: Long)

    @Query("SELECT * FROM water_logs WHERE dateStr = :dateStr ORDER BY timestamp DESC")
    fun observeWaterForDate(dateStr: String): Flow<List<WaterLogEntity>>

    @Query("SELECT COALESCE(SUM(amountMl), 0) FROM water_logs WHERE dateStr = :dateStr")
    suspend fun getWaterTotalForDate(dateStr: String): Int

    @Query("SELECT * FROM water_logs ORDER BY timestamp DESC LIMIT 200")
    suspend fun getAllWaterLogs(): List<WaterLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWaterLog(log: WaterLogEntity): Long

    @Query("DELETE FROM water_logs WHERE id = :id")
    suspend fun deleteWaterLog(id: Long)

    @Query("SELECT * FROM yoga_sessions ORDER BY timestamp DESC LIMIT 100")
    fun observeYogaSessions(): Flow<List<YogaSessionEntity>>

    @Query("SELECT * FROM yoga_sessions ORDER BY timestamp DESC LIMIT 200")
    suspend fun getAllYogaSessions(): List<YogaSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertYogaSession(session: YogaSessionEntity): Long

    @Query("SELECT * FROM vital_logs ORDER BY timestamp DESC LIMIT 120")
    fun observeVitalLogs(): Flow<List<VitalLogEntity>>

    @Query("SELECT * FROM vital_logs ORDER BY timestamp DESC LIMIT 200")
    suspend fun getAllVitalLogs(): List<VitalLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVitalLog(vital: VitalLogEntity): Long

    @Query("DELETE FROM vital_logs WHERE id = :id")
    suspend fun deleteVitalLog(id: Long)

    @Query("SELECT * FROM custom_learned_medicines")
    suspend fun getAllCustomLearned(): List<CustomLearnedMedicineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomLearned(item: CustomLearnedMedicineEntity): Long
}

@Database(
    entities = [
        MedicineEntity::class,
        DoseLogEntity::class,
        WaterLogEntity::class,
        YogaSessionEntity::class,
        VitalLogEntity::class,
        CustomLearnedMedicineEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class CarePlusDatabase : RoomDatabase() {
    abstract fun dao(): CarePlusDao

    companion object {
        @Volatile
        private var INSTANCE: CarePlusDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medicines ADD COLUMN prescriptionName TEXT NOT NULL DEFAULT 'My Prescription'")
            }
        }

        fun getInstance(context: Context): CarePlusDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CarePlusDatabase::class.java,
                    "careplus_wellness.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
