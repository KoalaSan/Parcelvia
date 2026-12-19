package com.koalasan.parcelvia.providers

import com.koalasan.parcelvia.core.model.CarrierClass

/**
 * Carrier catalog. Patterns come from publicly documented number formats; numeric
 * Spanish formats overlap, hence low confidence. Classification is honest for
 * v0.1.0: no carrier is OPERATIVE until verified end-to-end with a real number
 * through a public endpoint without auth/CAPTCHA. See docs/TRANSPORTISTAS.md.
 */
data class Carrier(
    val id: String,
    val name: String,
    val country: String,
    val classification: CarrierClass,
    /** Official tracking URL template with {n}, or official homepage if no deep link is verified. */
    val officialUrl: String?,
    val domains: List<String> = emptyList(),
    val patterns: List<Pair<Regex, Int>> = emptyList(),
    val needsApiKey: Boolean = false,
) {
    fun trackingUrl(number: String): String? =
        officialUrl?.replace("{n}", java.net.URLEncoder.encode(number, "UTF-8"))
}

private fun p(pattern: String, confidence: Int) = Regex(pattern) to confidence

object Carriers {
    val all: List<Carrier> = listOf(
        // ---- España (prioridad) ----
        Carrier("correos", "Correos", "ES", CarrierClass.PENDING,
            "https://www.correos.es/es/es/herramientas/localizador/envios/detalle?tracking-number={n}",
            listOf("correos.es"),
            listOf(p("^[A-Z]{2}\\d{9}ES$", 85), p("^PR\\d{15}C$", 80), p("^[A-Z0-9]{23}$", 35))),
        Carrier("correos-express", "Correos Express", "ES", CarrierClass.PENDING,
            "https://www.correosexpress.com/", listOf("correosexpress.com"),
            listOf(p("^\\d{23}$", 30), p("^\\d{16}$", 25))),
        Carrier("seur", "SEUR", "ES", CarrierClass.PENDING,
            "https://www.seur.com/", listOf("seur.com"),
            listOf(p("^\\d{14}$", 20), p("^\\d{10,13}$", 15))),
        Carrier("mrw", "MRW", "ES", CarrierClass.PENDING,
            "https://www.mrw.es/", listOf("mrw.es"),
            listOf(p("^\\d{5}/\\d{7}$", 75), p("^[A-Z0-9]{12}$", 15))),
        Carrier("gls-es", "GLS España", "ES", CarrierClass.PENDING,
            "https://gls-group.com/ES/es/home", listOf("gls-group.com", "gls-spain.es"),
            listOf(p("^\\d{18}$", 30), p("^\\d{11}$", 20))),
        Carrier("nacex", "NACEX", "ES", CarrierClass.PENDING,
            "https://www.nacex.es/", listOf("nacex.es"),
            listOf(p("^\\d{4}/\\d{8}$", 75))),
        Carrier("ctt", "CTT Express", "ES", CarrierClass.PENDING,
            "https://www.cttexpress.com/", listOf("cttexpress.com"),
            listOf(p("^\\d{22}$", 30), p("^\\d{25}$", 30))),
        Carrier("inpost-es", "InPost España", "ES", CarrierClass.PENDING,
            "https://inpost.es/", listOf("inpost.es", "mondialrelay"),
            listOf(p("^FV\\d{8}$", 70))),
        Carrier("paack", "Paack", "ES", CarrierClass.PENDING,
            "https://paack.co/", listOf("paack.co"),
            listOf(p("^PK\\d{18}$", 70))),
        Carrier("tipsa", "TIPSA", "ES", CarrierClass.PENDING,
            "https://www.tip-sa.com/", listOf("tip-sa.com"),
            listOf(p("^\\d{22}$", 20))),
        Carrier("sending", "Sending", "ES", CarrierClass.PENDING,
            "https://www.sending.es/", listOf("sending.es"),
            listOf(p("^\\d{12}$", 15))),
        Carrier("dhl", "DHL", "ES", CarrierClass.LIMITED,
            "https://www.dhl.com/es-es/home/rastreo.html?tracking-id={n}", listOf("dhl.com"),
            listOf(p("^JJD\\d{16,20}$", 60), p("^\\d{10}$", 25)), needsApiKey = true),
        Carrier("ups", "UPS", "ES", CarrierClass.LIMITED,
            "https://www.ups.com/track?tracknum={n}", listOf("ups.com"),
            listOf(p("^1Z[A-Z0-9]{16}$", 95)), needsApiKey = true),
        Carrier("fedex", "FedEx", "ES", CarrierClass.LIMITED,
            "https://www.fedex.com/fedextrack/?trknbr={n}", listOf("fedex.com"),
            listOf(p("^\\d{12}$", 20), p("^\\d{15}$", 25), p("^\\d{20}$", 20)), needsApiKey = true),
        Carrier("amazon", "Amazon Logistics", "ES", CarrierClass.INCOMPATIBLE,
            "https://www.amazon.es/gp/your-account/order-history", listOf("amazon.es", "amazon.com"),
            listOf(p("^TB[ACM]\\d{12}$", 85))),
        // ---- Internacionales ----
        Carrier("cainiao", "Cainiao", "INT", CarrierClass.PENDING,
            "https://global.cainiao.com/", listOf("cainiao.com"),
            listOf(p("^LP\\d{14,18}$", 80), p("^CNG\\d{14}$", 80), p("^AP\\d{14}$", 70), p("^[A-Z]{2}\\d{9}CN$", 60))),
        Carrier("yunexpress", "YunExpress", "INT", CarrierClass.INCOMPATIBLE,
            "https://www.yuntrack.com/", listOf("yuntrack.com", "yunexpress.com"),
            listOf(p("^YT\\d{16}$", 85))),
        Carrier("4px", "4PX", "INT", CarrierClass.PENDING,
            "https://track.4px.com/", listOf("4px.com"),
            listOf(p("^4PX\\d{16}$", 80))),
        Carrier("usps", "USPS", "US", CarrierClass.PENDING,
            "https://tools.usps.com/go/TrackConfirmAction?tLabels={n}", listOf("usps.com"),
            listOf(p("^9[0-9]{19,21}$", 60), p("^[A-Z]{2}\\d{9}US$", 80))),
        Carrier("royal-mail", "Royal Mail", "GB", CarrierClass.PENDING,
            "https://www.royalmail.com/track-your-item#/tracking-results/{n}", listOf("royalmail.com"),
            listOf(p("^[A-Z]{2}\\d{9}GB$", 85))),
        Carrier("china-post", "China Post", "CN", CarrierClass.PENDING,
            "https://www.11185.com.cn/", listOf("11185.com.cn"),
            listOf(p("^[A-Z]{2}\\d{9}CN$", 55))),
        Carrier("dpd", "DPD", "INT", CarrierClass.PENDING,
            "https://www.dpd.com/", listOf("dpd.com", "dpd.es"),
            listOf(p("^\\d{14}$", 18))),
        Carrier("postnl", "PostNL", "NL", CarrierClass.PENDING,
            "https://postnl.nl/", listOf("postnl.nl"),
            listOf(p("^3S[A-Z0-9]{11,13}$", 70), p("^[A-Z]{2}\\d{9}NL$", 80))),
        Carrier("japan-post", "Japan Post", "JP", CarrierClass.PENDING,
            "https://www.post.japanpost.jp/", listOf("japanpost.jp"),
            listOf(p("^[A-Z]{2}\\d{9}JP$", 85))),
        Carrier("singapore-post", "Singapore Post", "SG", CarrierClass.PENDING,
            "https://www.singpost.com/track-items", listOf("singpost.com"),
            listOf(p("^[A-Z]{2}\\d{9}SG$", 85))),
        Carrier("colissimo", "Colissimo", "FR", CarrierClass.PENDING,
            "https://www.laposte.fr/outils/suivre-vos-envois?code={n}", listOf("laposte.fr"),
            listOf(p("^[A-Z0-9]{13}$", 30), p("^[A-Z]{2}\\d{9}FR$", 80))),
        Carrier("other", "Otro / manual", "INT", CarrierClass.PENDING, null),
    )
    fun byId(id: String?): Carrier = all.firstOrNull { it.id == id } ?: all.last()
}
