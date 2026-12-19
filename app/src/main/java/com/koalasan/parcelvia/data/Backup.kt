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

/** CSV simple (0.2.0): nombre,numero,transportista,estado,eta,notas,etiquetas. */
object CsvCodec {
    private fun esc(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' })
            "\"" + value.replace("\"", "\"\"") + "\"" else value

    fun encode(parcels: List<ParcelEntity>): String = buildString {
        appendLine("name,trackingNumber,carrierId,status,estimatedDelivery,notes,labels")
        parcels.forEach { p ->
            appendLine(listOf(p.name, p.trackingNumber, p.carrierId, p.status,
                p.estimatedDelivery?.toString() ?: "", p.notes, p.labels)
                .joinToString(",") { esc(it) })
        }
    }

    fun decode(text: String): List<BackupParcel> =
        text.lineSequence().drop(1).map { it.trim() }.filter { it.isNotEmpty() }
            .mapNotNull { line ->
                val cols = splitLine(line)
                if (cols.size < 3 || cols[1].isBlank()) null
                else BackupParcel(
                    name = cols[0].ifBlank { cols[1] },
                    trackingNumber = cols[1],
                    carrierId = cols[2].ifBlank { "other" },
                    status = cols.getOrNull(3)?.ifBlank { "UNKNOWN" } ?: "UNKNOWN",
                    estimatedDelivery = cols.getOrNull(4)?.toLongOrNull(),
                    notes = cols.getOrNull(5) ?: "",
                    labels = cols.getOrNull(6) ?: "",
                )
            }.toList()

    private fun splitLine(line: String): List<String> {
        val out = mutableListOf<String>(); val cur = StringBuilder(); var quoted = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                quoted && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> { cur.append('"'); i++ }
                c == '"' -> quoted = !quoted
                c == ',' && !quoted -> { out += cur.toString(); cur.clear() }
                else -> cur.append(c)
            }
            i++
        }
        out += cur.toString()
        return out
    }
}
