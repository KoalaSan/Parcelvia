package com.koalasan.parcelvia.detection

import com.koalasan.parcelvia.core.model.ParcelStatus
import com.koalasan.parcelvia.providers.Carrier
import com.koalasan.parcelvia.providers.Carriers

data class Candidate(val trackingNumber: String, val carrier: Carrier?, val confidence: Int)

/** Offline detection built from publicly documented number formats. Numeric formats
 *  overlap heavily in Spain, so low-confidence candidates always need user confirmation. */
object Detection {
    fun normalize(raw: String): String =
        raw.uppercase().replace(Regex("[\\s\\-]"), "").trim().trim('.', ',', ';', ':', ')', '(')

    /** UPU S10 check digit (public standard): weights 8,6,4,2,3,5,9,7. */
    fun s10Valid(number: String): Boolean {
        if (!Regex("^[A-Z]{2}\\d{9}[A-Z]{2}$").matches(number)) return false
        val digits = number.substring(2, 10).map { it.digitToInt() }
        val weights = listOf(8, 6, 4, 2, 3, 5, 9, 7)
        val sum = digits.zip(weights).sumOf { (d, w) -> d * w }
        var check = 11 - (sum % 11)
        if (check == 10) check = 0 else if (check == 11) check = 5
        return check == number[10].digitToInt()
    }

    fun candidatesFor(raw: String): List<Candidate> {
        val n = normalize(raw)
        if (n.length < 6) return emptyList()
        val out = mutableListOf<Candidate>()
        for (carrier in Carriers.all) {
            for ((pattern, base) in carrier.patterns) {
                if (pattern.matches(n)) {
                    var conf = base
                    if (s10Valid(n)) conf += 25
                    out += Candidate(n, carrier, conf.coerceAtMost(100))
                    break
                }
            }
        }
        return out.sortedByDescending { it.confidence }
    }

    fun bestCarrier(raw: String): Candidate? = candidatesFor(raw).firstOrNull()

    private val urlRegex = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val tokenRegex = Regex("""[A-Za-z]{0,4}\d[\w/\-]{5,30}""")

    /** Extract tracking candidates from pasted email text, links or multi-line lists. */
    fun extract(text: String): List<Candidate> {
        val found = LinkedHashMap<String, Candidate>()
        fun offer(raw: String, hintCarrierId: String? = null) {
            val n = normalize(raw)
            if (n.length < 8 || n.all { it.isDigit() } && n.length < 10) return
            if (!Regex("^[A-Z0-9/]+$").matches(n) || n.none { it.isDigit() }) return
            val cands = candidatesFor(n)
            val chosen = when {
                hintCarrierId != null -> Candidate(n, Carriers.byId(hintCarrierId), 90)
                cands.isNotEmpty() -> cands.first()
                else -> return
            }
            val prev = found[n]
            if (prev == null || chosen.confidence > prev.confidence) found[n] = chosen
        }
        // Links first: carrier domain is strong context.
        for (m in urlRegex.findAll(text)) {
            val url = m.value
            val hint = Carriers.all.firstOrNull { c -> c.domains.any { url.contains(it, true) } }?.id
            val query = url.substringAfter('?', "")
            for (part in (query.split('&') + url.split('/'))) {
                offer(part.substringAfter('='), hint)
            }
        }
        // Then bare tokens, line by line (multi-import: one parcel per line).
        for (line in text.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || urlRegex.containsMatchIn(trimmed) && trimmed.startsWith("http")) continue
            for (m in tokenRegex.findAll(trimmed)) offer(m.value)
        }
        return found.values.sortedByDescending { it.confidence }
    }

    /** Deduplication key: same normalized number = same parcel, regardless of carrier guess. */
    fun dedupeKey(number: String) = normalize(number)
    fun isDuplicate(number: String, existing: Collection<String>) =
        existing.any { dedupeKey(it) == dedupeKey(number) }
}

/** Keyword normalization of carrier messages (ES/EN). Unknown stays unknown: never invent. */
object StatusNormalizer {
    private val rules: List<Pair<ParcelStatus, List<String>>> = listOf(
        ParcelStatus.DELIVERED to listOf("entregado", "delivered", "entrega realizada"),
        ParcelStatus.OUT_FOR_DELIVERY to listOf("en reparto", "out for delivery", "en proceso de entrega", "reparto para su entrega"),
        ParcelStatus.AVAILABLE_PICKUP to listOf("disponible para recoger", "available for pickup", "listo para recoger", "en punto de recogida", "en oficina"),
        ParcelStatus.FAILED to listOf("ausente", "entrega fallida", "delivery attempt", "no se ha podido entregar", "intento de entrega"),
        ParcelStatus.CUSTOMS to listOf("aduana", "customs", "despacho aduanero"),
        ParcelStatus.DISTRIBUTION to listOf("centro logístico", "centro de distribución", "distribution centre", "distribution center", "clasificado", "alta en la unidad", "centro de tratamiento", "hub"),
        ParcelStatus.RETURNED to listOf("devuelto", "returned to sender", "devolución al remitente"),
        ParcelStatus.DELAYED to listOf("retrasado", "delayed", "demora"),
        ParcelStatus.ISSUE to listOf("incidencia", "exception", "problema", "retenido"),
        ParcelStatus.PICKED_UP to listOf("recogido", "picked up", "admitido", "admisión en origen"),
        ParcelStatus.PENDING_PICKUP to listOf("pendiente de recogida", "pending pickup", "prerregistrado", "pre-admisión", "preparando"),
        ParcelStatus.INFO_RECEIVED to listOf("información recibida", "information received", "etiqueta creada", "label created", "registrado en los sistemas"),
        ParcelStatus.IN_TRANSIT to listOf("en tránsito", "in transit", "en camino", "salida de", "en ruta", "departed", "llegada a"),
    )
    fun normalize(message: String?): ParcelStatus {
        if (message.isNullOrBlank()) return ParcelStatus.UNKNOWN
        val m = message.lowercase()
        for ((status, keys) in rules) if (keys.any { m.contains(it) }) return status
        return ParcelStatus.UNKNOWN
    }
}
