package com.koalasan.parcelvia.data

import com.koalasan.parcelvia.core.db.EventEntity
import com.koalasan.parcelvia.core.db.ParcelEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupParcel(
    val name: String, val trackingNumber: String, val carrierId: String,
    val direction: String = "INCOMING", val status: String = "UNKNOWN",
    val statusMessage: String? = null, val estimatedDelivery: Long? = null,
    val lastLocation: String? = null, val notes: String = "", val labels: String = "",
    val favorite: Boolean = false, val archived: Boolean = false,
    val createdAt: Long = 0, val events: List<BackupEvent> = emptyList(),
)
@Serializable
data class BackupEvent(val timestamp: Long, val status: String, val title: String,
    val description: String? = null, val location: String? = null, val source: String = "manual")
@Serializable
data class Backup(val app: String = "parcelvia", val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(), val parcels: List<BackupParcel> = emptyList())

object BackupCodec {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    fun encode(parcels: List<Pair<ParcelEntity, List<EventEntity>>>): String = json.encodeToString(
        Backup(parcels = parcels.map { (p, events) ->
            BackupParcel(p.name, p.trackingNumber, p.carrierId, p.direction, p.status, p.statusMessage,
                p.estimatedDelivery, p.lastLocation, p.notes, p.labels, p.favorite, p.archived, p.createdAt,
                events.map { BackupEvent(it.timestamp, it.status, it.title, it.description, it.location, it.source) })
        }))
    fun decode(text: String): Backup {
        val backup = json.decodeFromString<Backup>(text)
        require(backup.app == "parcelvia") { "not a Parcelvia backup" }
        return backup
    }
}
