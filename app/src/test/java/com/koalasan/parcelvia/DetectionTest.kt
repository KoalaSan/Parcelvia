package com.koalasan.parcelvia

import com.koalasan.parcelvia.core.model.ParcelStatus
import com.koalasan.parcelvia.detection.Detection
import com.koalasan.parcelvia.detection.StatusNormalizer
import org.junit.Assert.*
import org.junit.Test

class DetectionTest {
    @Test fun upsDetectedWithHighConfidence() {
        val c = Detection.bestCarrier("1Z999AA10123456784")
        assertEquals("ups", c?.carrier?.id); assertTrue((c?.confidence ?: 0) >= 90)
    }
    @Test fun correosS10Detected() {
        assertEquals("correos", Detection.bestCarrier("LX557994815ES")?.carrier?.id)
    }
    @Test fun cainiaoDetected() {
        assertEquals("cainiao", Detection.bestCarrier("LP00724622449605")?.carrier?.id)
    }
    @Test fun amazonDetected() {
        assertEquals("amazon", Detection.bestCarrier("TBA123456789012")?.carrier?.id)
    }
    @Test fun s10CheckDigit() {
        // Construct a valid S10: serial 12345678, weights 8,6,4,2,3,5,9,7
        val serial = "12345678"; val weights = listOf(8, 6, 4, 2, 3, 5, 9, 7)
        var check = 11 - (serial.map { it.digitToInt() }.zip(weights).sumOf { (d, w) -> d * w } % 11)
        if (check == 10) check = 0 else if (check == 11) check = 5
        assertTrue(Detection.s10Valid("RA${serial}${check}ES"))
        assertFalse(Detection.s10Valid("RA${serial}${(check + 1) % 10}ES"))
    }
    @Test fun extractFromEmailText() {
        val text = "Hola, tu pedido va con UPS: 1Z999AA10123456784. Gracias."
        val found = Detection.extract(text)
        assertEquals(1, found.size); assertEquals("ups", found[0].carrier?.id)
    }
    @Test fun extractFromLinkUsesDomain() {
        val text = "Sigue tu envío: https://www.correos.es/es/es/herramientas/localizador/envios/detalle?tracking-number=LX557994815ES"
        val found = Detection.extract(text)
        assertTrue(found.any { it.trackingNumber == "LX557994815ES" && it.carrier?.id == "correos" })
    }
    @Test fun extractMultipleLines() {
        val found = Detection.extract("1Z999AA10123456784\nLP00724622449605\nYT1234567890123456")
        assertEquals(3, found.size)
    }
    @Test fun deduplicationIgnoresFormatting() {
        assertTrue(Detection.isDuplicate("1z 999aa1-0123456784", listOf("1Z999AA10123456784")))
        assertFalse(Detection.isDuplicate("LP00724622449605", listOf("1Z999AA10123456784")))
    }
    @Test fun statusNormalizationSpanish() {
        assertEquals(ParcelStatus.OUT_FOR_DELIVERY, StatusNormalizer.normalize("En reparto para su entrega"))
        assertEquals(ParcelStatus.DELIVERED, StatusNormalizer.normalize("Entregado al destinatario"))
        assertEquals(ParcelStatus.CUSTOMS, StatusNormalizer.normalize("Entrada en aduana"))
        assertEquals(ParcelStatus.FAILED, StatusNormalizer.normalize("Ausente: nuevo intento"))
        assertEquals(ParcelStatus.UNKNOWN, StatusNormalizer.normalize("Texto sin sentido"))
        assertEquals(ParcelStatus.UNKNOWN, StatusNormalizer.normalize(null))
    }
}
