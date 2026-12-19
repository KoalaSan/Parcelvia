package com.koalasan.parcelvia.core.db

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "parcels", indices = [Index(value = ["trackingNumber"], unique = true)])
data class ParcelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val trackingNumber: String,
    val carrierId: String,
    val direction: String = "INCOMING",
    val status: String = "UNKNOWN",
    val statusMessage: String? = null,
    val estimatedDelivery: Long? = null,
    val lastLocation: String? = null,
    val notes: String = "",
    val photoUri: String? = null,
    val labels: String = "", // comma-separated label names
    val favorite: Boolean = false,
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastCheckedAt: Long? = null,
) {
    val labelList: List<String> get() = labels.split(',').map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(
    tableName = "events",
    foreignKeys = [ForeignKey(ParcelEntity::class, ["id"], ["parcelId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("parcelId")],
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val parcelId: Long,
    val timestamp: Long,
    val status: String,
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val source: String = "manual", // manual | provider | system
)

@Entity(tableName = "labels")
data class LabelEntity(
    @PrimaryKey val name: String,
    val colorArgb: Int = 0xFF0E6B5C.toInt(),
)

@Dao
interface ParcelDao {
    @Query("SELECT * FROM parcels ORDER BY favorite DESC, updatedAt DESC")
    fun observeAll(): Flow<List<ParcelEntity>>
    @Query("SELECT * FROM parcels WHERE id = :id") fun observe(id: Long): Flow<ParcelEntity?>
    @Query("SELECT * FROM parcels WHERE id = :id") suspend fun byId(id: Long): ParcelEntity?
    @Query("SELECT trackingNumber FROM parcels") suspend fun allNumbers(): List<String>
    @Query("SELECT * FROM parcels WHERE archived = 0") suspend fun active(): List<ParcelEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(p: ParcelEntity): Long
    @Update suspend fun update(p: ParcelEntity)
    @Delete suspend fun delete(p: ParcelEntity)
    @Query("SELECT * FROM events WHERE parcelId = :parcelId ORDER BY timestamp DESC")
    fun observeEvents(parcelId: Long): Flow<List<EventEntity>>
    @Query("SELECT * FROM events WHERE parcelId = :parcelId ORDER BY timestamp ASC")
    suspend fun events(parcelId: Long): List<EventEntity>
    @Insert suspend fun insertEvent(e: EventEntity): Long
    @Query("DELETE FROM events WHERE parcelId = :parcelId AND source = 'provider'")
    suspend fun deleteProviderEvents(parcelId: Long)
    @Query("SELECT * FROM labels ORDER BY name") fun observeLabels(): Flow<List<LabelEntity>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertLabel(l: LabelEntity)
}

@Database(entities = [ParcelEntity::class, EventEntity::class, LabelEntity::class], version = 1, exportSchema = true)
abstract class ParcelviaDb : RoomDatabase() {
    abstract fun dao(): ParcelDao
    companion object {
        @Volatile private var instance: ParcelviaDb? = null
        fun get(context: Context): ParcelviaDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, ParcelviaDb::class.java, "parcelvia.db")
                .build().also { instance = it }
        }
    }
}
