package com.koalasan.parcelvia.data

import android.content.Context
import com.koalasan.parcelvia.R
import com.koalasan.parcelvia.core.db.*
import com.koalasan.parcelvia.core.model.ParcelStatus
import com.koalasan.parcelvia.detection.Candidate
import com.koalasan.parcelvia.detection.Detection
import com.koalasan.parcelvia.providers.ProviderOutcome
import com.koalasan.parcelvia.providers.ProviderRegistry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class Repository(private val context: Context) {
    private val dao = ParcelviaDb.get(context).dao()
    val parcels: Flow<List<ParcelEntity>> = dao.observeAll()
    val labels: Flow<List<LabelEntity>> = dao.observeLabels()
    fun parcel(id: Long) = dao.observe(id)
    fun events(id: Long) = dao.observeEvents(id)

    suspend fun save(parcel: ParcelEntity, isNew: Boolean): Long {
        val now = System.currentTimeMillis()
        val normalized = parcel.copy(trackingNumber = Detection.normalize(parcel.trackingNumber), updatedAt = now)
        normalized.labelList.forEach { dao.insertLabel(LabelEntity(it)) }
        return if (isNew) {
            val id = dao.insert(normalized.copy(createdAt = now))
            if (id > 0) dao.insertEvent(EventEntity(parcelId = id, timestamp = now,
                status = normalized.status, title = context.getString(R.string.event_created), source = "system"))
            id
        } else { dao.update(normalized); normalized.id }
    }

    suspend fun delete(parcel: ParcelEntity) = dao.delete(parcel)

    /** Duplica con número sufijado (el índice único impide repetir número). */
    suspend fun duplicate(parcel: ParcelEntity): Long {
        val existing = dao.allNumbers().toSet()
        var n = 2; var number = "${parcel.trackingNumber}-$n"
        while (number in existing) { n++; number = "${parcel.trackingNumber}-$n" }
        return save(parcel.copy(id = 0, name = parcel.name + " (copia)",
            trackingNumber = number, archived = false), isNew = true)
    }

    suspend fun exportCsv(): String = CsvCodec.encode(parcels.first())

    suspend fun importCsv(text: String): Int {
        val existing = dao.allNumbers().toMutableList(); var imported = 0
        for (bp in CsvCodec.decode(text)) {
            if (Detection.isDuplicate(bp.trackingNumber, existing)) continue
            val id = save(ParcelEntity(name = bp.name, trackingNumber = bp.trackingNumber,
                carrierId = bp.carrierId, status = bp.status,
                estimatedDelivery = bp.estimatedDelivery, notes = bp.notes,
                labels = bp.labels), isNew = true)
            if (id > 0) { imported++; existing += bp.trackingNumber }
        }
        return imported
    }

    /** Modo demo etiquetado: paquetes de ejemplo con etiqueta "demo", borrables en bloque. */
    suspend fun addDemoParcels(): Int {
        val now = System.currentTimeMillis()
        val demo = listOf(
            Triple("Demo: zapatillas", "DEMO000000001", "correos"),
            Triple("Demo: libro", "DEMO000000002", "seur"),
            Triple("Demo: regalo", "DEMO000000003", "inpost-es"),
        )
        var added = 0
        demo.forEachIndexed { i, (name, number, carrier) ->
            val id = save(ParcelEntity(name = name, trackingNumber = number, carrierId = carrier,
                status = listOf("OUT_FOR_DELIVERY", "IN_TRANSIT", "DELIVERED")[i],
                estimatedDelivery = now + (i + 1) * 86_400_000L,
                labels = "demo"), isNew = true)
            if (id > 0) added++
        }
        return added
    }

    suspend fun removeDemoParcels(): Int {
        val demo = parcels.first().filter { "demo" in it.labelList }
        demo.forEach { dao.delete(it) }
        return demo.size
    }

    /** Copia automática local: JSON en almacenamiento interno de la app. */
    suspend fun writeAutoBackup() {
        val file = java.io.File(context.filesDir, "parcelvia-autobackup.json")
        file.writeText(exportJson())
    }

    suspend fun setManualStatus(parcel: ParcelEntity, status: ParcelStatus) {
        val now = System.currentTimeMillis()
        dao.update(parcel.copy(status = status.name, updatedAt = now))
        dao.insertEvent(EventEntity(parcelId = parcel.id, timestamp = now, status = status.name,
            title = context.getString(R.string.event_manual), source = "manual"))
    }

    /** Returns imported count to skipped-duplicates count. */
    suspend fun importCandidates(candidates: List<Candidate>): Pair<Int, Int> {
        val existing = dao.allNumbers().toMutableList()
        var imported = 0; var skipped = 0
        for (c in candidates) {
            if (Detection.isDuplicate(c.trackingNumber, existing)) { skipped++; continue }
            val carrier = c.carrier ?: continue
            val id = save(ParcelEntity(name = carrier.name, trackingNumber = c.trackingNumber,
                carrierId = carrier.id), isNew = true)
            if (id > 0) { imported++; existing += c.trackingNumber } else skipped++
        }
        return imported to skipped
    }

    suspend fun refresh(parcel: ParcelEntity, apiKeys: Map<String, String>): ProviderOutcome {
        val provider = ProviderRegistry.forCarrier(parcel.carrierId)
        val outcome = provider.track(parcel.trackingNumber, apiKeys[parcel.carrierId])
        val now = System.currentTimeMillis()
        when (outcome) {
            is ProviderOutcome.Success -> {
                val r = outcome.result
                dao.deleteProviderEvents(parcel.id)
                r.events.forEach { e -> dao.insertEvent(EventEntity(parcelId = parcel.id,
                    timestamp = e.timestamp, status = e.status.name, title = e.title,
                    description = e.description, location = e.location, source = "provider")) }
                dao.update(parcel.copy(status = r.status.name, statusMessage = r.message ?: parcel.statusMessage,
                    estimatedDelivery = r.estimatedDelivery ?: parcel.estimatedDelivery,
                    lastLocation = r.lastLocation ?: parcel.lastLocation,
                    updatedAt = now, lastCheckedAt = now))
            }
            else -> dao.update(parcel.copy(lastCheckedAt = now))
        }
        return outcome
    }

    /** Refresh all active parcels; returns parcels whose status changed (for notifications). */
    suspend fun refreshAll(apiKeys: Map<String, String>, autoArchiveDays: Int): List<ParcelEntity> {
        val changed = mutableListOf<ParcelEntity>()
        for (parcel in dao.active()) {
            val before = parcel.status
            if (refresh(parcel, apiKeys) is ProviderOutcome.Success) {
                dao.byId(parcel.id)?.let { if (it.status != before) changed += it }
            }
        }
        if (autoArchiveDays > 0) {
            val cutoff = System.currentTimeMillis() - autoArchiveDays * 86_400_000L
            dao.active().filter { ParcelStatus.from(it.status).isFinal && it.updatedAt < cutoff }
                .forEach { dao.update(it.copy(archived = true)) }
        }
        return changed
    }

    suspend fun exportJson(): String {
        val all = parcels.first()
        return BackupCodec.encode(all.map { it to dao.events(it.id) })
    }

    /** Import a backup, skipping duplicates. Returns imported count. */
    suspend fun importJson(text: String): Int {
        val backup = BackupCodec.decode(text)
        val existing = dao.allNumbers().toMutableList()
        var imported = 0
        for (bp in backup.parcels) {
            if (Detection.isDuplicate(bp.trackingNumber, existing)) continue
            val id = dao.insert(ParcelEntity(name = bp.name, trackingNumber = Detection.normalize(bp.trackingNumber),
                carrierId = bp.carrierId, direction = bp.direction, status = bp.status,
                statusMessage = bp.statusMessage, estimatedDelivery = bp.estimatedDelivery,
                lastLocation = bp.lastLocation, notes = bp.notes, labels = bp.labels,
                favorite = bp.favorite, archived = bp.archived,
                createdAt = if (bp.createdAt > 0) bp.createdAt else System.currentTimeMillis()))
            if (id > 0) {
                bp.events.forEach { e -> dao.insertEvent(EventEntity(parcelId = id, timestamp = e.timestamp,
                    status = e.status, title = e.title, description = e.description,
                    location = e.location, source = e.source)) }
                bp.labels.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                    .forEach { dao.insertLabel(LabelEntity(it)) }
                imported++; existing += bp.trackingNumber
            }
        }
        return imported
    }
}
