package com.staywatch.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.withTransaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "trips")
data class Trip(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String
)

@Entity(
    tableName = "trip_stays",
    foreignKeys = [ForeignKey(entity = Trip::class, parentColumns = ["id"], childColumns = ["tripId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("tripId")]
)
data class TripStay(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    val place: String,
    val fromDate: String,
    val toDate: String,
    val isBooked: Boolean,
    val bookingUrl: String,
    val mapUrl: String,
    val notes: String,
    @ColumnInfo(defaultValue = "''") val confirmationNumber: String = "",
    @ColumnInfo(defaultValue = "''") val checkInTime: String = "",
    @ColumnInfo(defaultValue = "1") val reminderDays: Int = 1,
    @ColumnInfo(defaultValue = "1") val reminderEnabled: Boolean = true
)

@Entity(tableName = "fuel_expenses", foreignKeys = [
    ForeignKey(entity = Trip::class, parentColumns = ["id"], childColumns = ["tripId"], onDelete = ForeignKey.SET_NULL),
    ForeignKey(entity = TripStay::class, parentColumns = ["id"], childColumns = ["stayId"], onDelete = ForeignKey.SET_NULL)
], indices = [Index("tripId"), Index("stayId"), Index(value = ["fingerprint"], unique = true)])
data class FuelExpense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long?,
    val date: String,
    val amountPaise: Long,
    val needsReview: Boolean,
    val fingerprint: String?,
    @ColumnInfo(defaultValue = "0") val dismissed: Boolean = false,
    val stayId: Long? = null
)

@Entity(tableName = "place_expenses", foreignKeys = [
    ForeignKey(entity = TripStay::class, parentColumns = ["id"], childColumns = ["stayId"], onDelete = ForeignKey.CASCADE)
], indices = [Index("stayId")])
data class PlaceExpense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val stayId: Long,
    val date: String,
    val category: String,
    val description: String,
    val amountPaise: Long
)

@Entity(tableName = "trip_checklist", foreignKeys = [
    ForeignKey(entity = Trip::class, parentColumns = ["id"], childColumns = ["tripId"], onDelete = ForeignKey.CASCADE)
], indices = [Index("tripId")])
data class ChecklistItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    val title: String,
    val isChecked: Boolean = false
)

internal val starterChecklist = listOf(
    "Driving licence and documents",
    "Bike condition and tyres",
    "Helmet and riding gear",
    "Emergency contacts",
    "Medicines and first-aid kit"
)

data class TripCostRow(
    val stayId: Long?,
    val category: String,
    val amountPaise: Long
)

data class TripExport(
    val name: String,
    val stays: List<TripStay>,
    val fuelExpenses: List<FuelExpense> = emptyList(),
    val placeExpenses: List<PlaceExpense> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList()
)

@Dao
interface TripDao {
    @Query("SELECT * FROM trips ORDER BY id DESC")
    fun observeTrips(): Flow<List<Trip>>

    @Query("SELECT * FROM trip_stays WHERE tripId = :tripId ORDER BY fromDate, id")
    fun observeStays(tripId: Long): Flow<List<TripStay>>

    @Query("SELECT * FROM trip_stays ORDER BY fromDate, id")
    fun observeAllStays(): Flow<List<TripStay>>

    @Query("SELECT * FROM trips ORDER BY id")
    suspend fun getTrips(): List<Trip>

    @Query("SELECT * FROM trip_stays WHERE tripId = :tripId ORDER BY fromDate, id")
    suspend fun getStays(tripId: Long): List<TripStay>

    @Query("SELECT * FROM trip_stays WHERE id = :id")
    suspend fun getStay(id: Long): TripStay?

    @Query("SELECT * FROM trip_stays")
    suspend fun getAllStays(): List<TripStay>

    @Query("SELECT * FROM fuel_expenses WHERE needsReview = 0 AND tripId IS NOT NULL AND dismissed = 0 ORDER BY date, id")
    suspend fun getAllSavedFuelExpenses(): List<FuelExpense>

    @Query("SELECT * FROM place_expenses ORDER BY date, id")
    suspend fun getAllPlaceExpenses(): List<PlaceExpense>

    @Query("SELECT * FROM trip_checklist ORDER BY id")
    suspend fun getAllChecklistItems(): List<ChecklistItem>

    @Query("SELECT * FROM trip_checklist WHERE tripId = :tripId ORDER BY id")
    fun observeChecklist(tripId: Long): Flow<List<ChecklistItem>>

    @Insert
    suspend fun insertChecklistItems(items: List<ChecklistItem>)

    @Insert
    suspend fun insertChecklistItem(item: ChecklistItem): Long

    @Update
    suspend fun updateChecklistItem(item: ChecklistItem): Int

    @Query("DELETE FROM trip_checklist WHERE id = :id AND tripId = :tripId")
    suspend fun deleteChecklistItem(id: Long, tripId: Long): Int

    @Query("""SELECT s.id AS stayId, e.category AS category, SUM(e.amountPaise) AS amountPaise
        FROM place_expenses e JOIN trip_stays s ON s.id = e.stayId
        WHERE s.tripId = :tripId GROUP BY s.id, e.category
        UNION ALL
        SELECT s.id AS stayId, 'Fuel' AS category, SUM(f.amountPaise) AS amountPaise
        FROM fuel_expenses f LEFT JOIN trip_stays s ON s.id = f.stayId AND s.tripId = f.tripId
        WHERE f.tripId = :tripId AND f.needsReview = 0 AND f.dismissed = 0
        GROUP BY s.id""")
    fun observeTripCosts(tripId: Long): Flow<List<TripCostRow>>

    @Query("DELETE FROM trips")
    suspend fun deleteAllTrips()

    @Insert
    suspend fun insertTrip(trip: Trip): Long

    @Update
    suspend fun updateTrip(trip: Trip): Int

    @Query("DELETE FROM trips WHERE id = :id")
    suspend fun deleteTrip(id: Long): Int

    @Insert
    suspend fun insertStay(stay: TripStay): Long

    @Update
    suspend fun updateStay(stay: TripStay): Int

    @Query("DELETE FROM trip_stays WHERE id = :id")
    suspend fun deleteStay(id: Long): Int

    @Query("SELECT DISTINCT tripId FROM trip_stays WHERE fromDate <= :date AND toDate >= :date")
    suspend fun matchingTrips(date: String): List<Long>

    @Query("SELECT * FROM trip_stays WHERE fromDate <= :date AND toDate >= :date")
    suspend fun matchingPlaces(date: String): List<TripStay>

    @Query("SELECT * FROM fuel_expenses WHERE dismissed = 0 AND (needsReview = 1 OR tripId IS NULL OR stayId IS NULL) ORDER BY date DESC, id DESC")
    fun observeFuelReview(): Flow<List<FuelExpense>>

    @Query("SELECT * FROM fuel_expenses WHERE stayId = :stayId AND needsReview = 0 AND dismissed = 0 ORDER BY date DESC, id DESC")
    fun observePlaceFuel(stayId: Long): Flow<List<FuelExpense>>

    @Query("""SELECT
        (SELECT COALESCE(SUM(amountPaise), 0) FROM place_expenses WHERE stayId = :stayId) +
        (SELECT COALESCE(SUM(amountPaise), 0) FROM fuel_expenses WHERE stayId = :stayId AND needsReview = 0 AND dismissed = 0)""")
    fun observePlaceTotal(stayId: Long): Flow<Long>

    @Query("SELECT * FROM fuel_expenses WHERE tripId = :tripId AND needsReview = 0 AND dismissed = 0 ORDER BY date DESC, id DESC")
    fun observeFuelExpenses(tripId: Long): Flow<List<FuelExpense>>

    @Query("SELECT * FROM fuel_expenses WHERE tripId = :tripId AND needsReview = 0 AND dismissed = 0 ORDER BY date, id")
    suspend fun getFuelExpenses(tripId: Long): List<FuelExpense>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFuelExpense(expense: FuelExpense): Long

    @Query("UPDATE fuel_expenses SET stayId = :stayId, tripId = (SELECT tripId FROM trip_stays WHERE id = :stayId), needsReview = 0 WHERE id = :id AND dismissed = 0 AND EXISTS (SELECT 1 FROM trip_stays WHERE id = :stayId)")
    suspend fun confirmFuelExpense(id: Long, stayId: Long): Int

    @Query("UPDATE fuel_expenses SET tripId = NULL, stayId = NULL, date = '', amountPaise = 0, needsReview = 0, dismissed = 1 WHERE id = :id AND dismissed = 0")
    suspend fun deleteFuelExpense(id: Long): Int

    @Query("DELETE FROM fuel_expenses WHERE needsReview = 0 AND tripId IS NOT NULL")
    suspend fun deleteSavedFuelExpenses()

    @Query("SELECT * FROM place_expenses WHERE stayId = :stayId ORDER BY date DESC, id DESC")
    fun observePlaceExpenses(stayId: Long): Flow<List<PlaceExpense>>

    @Query("SELECT * FROM place_expenses WHERE stayId = :stayId ORDER BY date, id")
    suspend fun getPlaceExpenses(stayId: Long): List<PlaceExpense>

    @Insert
    suspend fun insertPlaceExpense(expense: PlaceExpense): Long

    @Update
    suspend fun updatePlaceExpense(expense: PlaceExpense): Int

    @Query("DELETE FROM place_expenses WHERE id = :id")
    suspend fun deletePlaceExpense(id: Long): Int
}

@Database(entities = [Trip::class, TripStay::class, FuelExpense::class, PlaceExpense::class, ChecklistItem::class], version = 5, exportSchema = false)
abstract class TripDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao

    suspend fun createTrip(name: String): Long = withTransaction {
        val dao = tripDao()
        val id = dao.insertTrip(Trip(name = name))
        dao.insertChecklistItems(starterChecklist.map { ChecklistItem(tripId = id, title = it) })
        id
    }

    suspend fun exportTrips(): List<TripExport> = withTransaction {
        val dao = tripDao()
        val trips = dao.getTrips()
        val stays = dao.getAllStays().sortedWith(compareBy(TripStay::fromDate, TripStay::id))
        val staysByTrip = stays.groupBy { it.tripId }
        val fuelByTrip = dao.getAllSavedFuelExpenses().groupBy { it.tripId }
        val expensesByPlace = dao.getAllPlaceExpenses().groupBy { it.stayId }
        val checklistByTrip = dao.getAllChecklistItems().groupBy { it.tripId }
        trips.map { trip ->
            val places = staysByTrip[trip.id].orEmpty()
            TripExport(trip.name, places, fuelByTrip[trip.id].orEmpty(), places.flatMap { expensesByPlace[it.id].orEmpty() },
                checklistByTrip[trip.id].orEmpty())
        }
    }

    suspend fun replaceTrips(trips: List<TripExport>): List<TripStay> = withTransaction {
        val dao = tripDao()
        dao.deleteSavedFuelExpenses()
        dao.deleteAllTrips()
        trips.flatMap { trip ->
            val id = dao.insertTrip(Trip(name = trip.name))
            dao.insertChecklistItems(trip.checklist.map { it.copy(id = 0, tripId = id) })
            val restored = trip.stays.map { stay ->
                val newStay = stay.copy(id = 0, tripId = id)
                newStay.copy(id = dao.insertStay(newStay))
            }
            val placeIds = trip.stays.zip(restored).associate { (old, new) -> old.id to new.id }
            trip.placeExpenses.forEach { expense ->
                dao.insertPlaceExpense(expense.copy(id = 0, stayId = placeIds.getValue(expense.stayId)))
            }
            trip.fuelExpenses.forEach { expense ->
                val stayId = expense.stayId?.let { placeIds.getValue(it) }
                dao.insertFuelExpense(expense.copy(id = 0, tripId = id, stayId = stayId, fingerprint = null))
            }
            restored
        }
    }

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trip_stays ADD COLUMN confirmationNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE trip_stays ADD COLUMN checkInTime TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE trip_stays ADD COLUMN reminderDays INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE trip_stays ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 1")
            }
        }
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS fuel_expenses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, tripId INTEGER, date TEXT NOT NULL, amountPaise INTEGER NOT NULL, needsReview INTEGER NOT NULL, fingerprint TEXT, dismissed INTEGER NOT NULL DEFAULT 0, FOREIGN KEY(tripId) REFERENCES trips(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fuel_expenses_tripId ON fuel_expenses (tripId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_fuel_expenses_fingerprint ON fuel_expenses (fingerprint)")
            }
        }
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE fuel_expenses ADD COLUMN stayId INTEGER REFERENCES trip_stays(id) ON UPDATE NO ACTION ON DELETE SET NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_fuel_expenses_stayId ON fuel_expenses (stayId)")
                db.execSQL("""UPDATE fuel_expenses SET stayId = (
                    SELECT s.id FROM trip_stays s WHERE s.tripId = fuel_expenses.tripId
                    AND s.fromDate <= fuel_expenses.date AND s.toDate >= fuel_expenses.date
                ) WHERE dismissed = 0 AND tripId IS NOT NULL AND (
                    SELECT COUNT(*) FROM trip_stays s WHERE s.tripId = fuel_expenses.tripId
                    AND s.fromDate <= fuel_expenses.date AND s.toDate >= fuel_expenses.date
                ) = 1""")
                db.execSQL("CREATE TABLE IF NOT EXISTS place_expenses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, stayId INTEGER NOT NULL, date TEXT NOT NULL, category TEXT NOT NULL, description TEXT NOT NULL, amountPaise INTEGER NOT NULL, FOREIGN KEY(stayId) REFERENCES trip_stays(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_place_expenses_stayId ON place_expenses (stayId)")
            }
        }
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS trip_checklist (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, tripId INTEGER NOT NULL, title TEXT NOT NULL, isChecked INTEGER NOT NULL, FOREIGN KEY(tripId) REFERENCES trips(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_trip_checklist_tripId ON trip_checklist (tripId)")
                starterChecklist.forEach { title ->
                    db.execSQL("INSERT INTO trip_checklist (tripId, title, isChecked) SELECT id, ?, 0 FROM trips", arrayOf(title))
                }
            }
        }
        @Volatile private var instance: TripDatabase? = null

        fun getDatabase(context: Context): TripDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, TripDatabase::class.java, "trips_database"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build().also { instance = it }
        }
    }
}
