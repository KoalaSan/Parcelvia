package com.koalasan.parcelvia

import com.koalasan.parcelvia.core.db.EventEntity
import com.koalasan.parcelvia.core.db.ParcelEntity
import com.koalasan.parcelvia.data.BackupCodec
import org.junit.Assert.*
import org.junit.Test

class BackupTest {
    @Test fun roundTrip() {
        val parcel = ParcelEntity(id = 7, name = "Zapatillas", trackingNumber = "LX557994815ES",
            carrierId = "correos", status = "IN_TRANSIT", labels = "casa,urgente", favorite = true)
        val event = EventEntity(parcelId = 7, timestamp = 123L, status = "IN_TRANSIT", title = "En camino")
        val decoded = BackupCodec.decode(BackupCodec.encode(listOf(parcel to listOf(event))))
        assertEquals(1, decoded.parcels.size)
        assertEquals("Zapatillas", decoded.parcels[0].name)
        assertEquals("LX557994815ES", decoded.parcels[0].trackingNumber)
        assertEquals(1, decoded.parcels[0].events.size)
        assertTrue(decoded.parcels[0].favorite)
    }
    @Test(expected = Exception::class) fun rejectsForeignJson() {
        BackupCodec.decode("""{"app":"other","parcels":[]}""")
    }
}
