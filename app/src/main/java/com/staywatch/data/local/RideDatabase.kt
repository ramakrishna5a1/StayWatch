package com.staywatch.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "rides")
data class Ride(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val origin: String
)

@Entity(
    tableName = "ride_stops",
    foreignKeys = [ForeignKey(entity = Ride::class, parentColumns = ["id"], childColumns = ["rideId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("rideId")]
)
data class RideStop(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rideId: Long,
    val destination: String,
    val arrivalDate: String,
    val departureDate: String
)

@Entity(
    tableName = "ride_points",
    foreignKeys = [ForeignKey(entity = Ride::class, parentColumns = ["id"], childColumns = ["rideId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("rideId")]
)
data class RidePoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rideId: Long,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long
)

@Dao
interface RideDao {
    @Query("SELECT * FROM rides ORDER BY id DESC")
    fun observeRides(): Flow<List<Ride>>

    @Query("SELECT * FROM ride_stops WHERE rideId = :rideId ORDER BY id")
    fun observeStops(rideId: Long): Flow<List<RideStop>>

    @Query("SELECT * FROM ride_points WHERE rideId = :rideId ORDER BY id DESC LIMIT 1")
    fun observeLatestPoint(rideId: Long): Flow<RidePoint?>

    @Query("SELECT * FROM ride_points WHERE rideId = :rideId ORDER BY timestamp DESC, id DESC LIMIT 20")
    fun observeRecentPoints(rideId: Long): Flow<List<RidePoint>>

    @Query("SELECT COUNT(*) FROM rides WHERE id = :rideId")
    suspend fun rideExists(rideId: Long): Int

    @Insert
    suspend fun addRide(ride: Ride): Long

    @Insert
    suspend fun addStop(stop: RideStop)

    @Insert
    suspend fun addPoint(point: RidePoint)

    @Query("DELETE FROM rides WHERE id = :rideId")
    suspend fun deleteRide(rideId: Long)

    @Query("DELETE FROM ride_stops WHERE id = :stopId")
    suspend fun deleteStop(stopId: Long)
}

@Database(entities = [Ride::class, RideStop::class, RidePoint::class], version = 1, exportSchema = false)
abstract class RideDatabase : RoomDatabase() {
    abstract fun rideDao(): RideDao

    companion object {
        @Volatile private var instance: RideDatabase? = null

        fun getDatabase(context: Context): RideDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, RideDatabase::class.java, "rides_database"
            ).build().also { instance = it }
        }
    }
}
