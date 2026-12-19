package com.koalasan.parcelvia.core.datastore

/** Lógica pura de personalización (0.2.0), testeable en JVM. */
enum class Greeting { MORNING, AFTERNOON, EVENING, NIGHT }

object Personal {
    fun greeting(hour: Int): Greeting = when (hour) {
        in 6..12 -> Greeting.MORNING
        in 13..20 -> Greeting.AFTERNOON
        in 21..23 -> Greeting.EVENING
        else -> Greeting.NIGHT
    }

    fun parseOrder(csv: String): List<HomeSection> {
        val parsed = csv.split(',').mapNotNull { name ->
            HomeSection.entries.firstOrNull { it.name == name.trim() }
        }.distinct()
        return parsed + HomeSection.entries.filter { it !in parsed }
    }

    fun parseHidden(csv: String): Set<HomeSection> =
        csv.split(',').mapNotNull { name ->
            HomeSection.entries.firstOrNull { it.name == name.trim() }
        }.toSet()

    fun move(order: List<HomeSection>, index: Int, direction: Int): List<HomeSection> {
        val target = index + direction
        if (index !in order.indices || target !in order.indices) return order
        return order.toMutableList().apply {
            val item = removeAt(index); add(target, item)
        }
    }

    fun toggleHidden(hidden: Set<HomeSection>, section: HomeSection): Set<HomeSection> =
        if (section in hidden) hidden - section else hidden + section

    fun parseCarrierColors(raw: String): Map<String, Int> =
        raw.split(';').mapNotNull { part ->
            val kv = part.split('=', limit = 2)
            if (kv.size != 2) null
            else kv[1].trim().toIntOrNull()?.let { kv[0].trim() to it }
        }.toMap()

    fun encodeCarrierColors(colors: Map<String, Int>): String =
        colors.entries.joinToString(";") { "${it.key}=${it.value}" }

    fun initialOf(name: String): String =
        name.trim().firstOrNull()?.uppercase() ?: "K"

    fun daysInTransit(createdAt: Long, now: Long): Long =
        ((now - createdAt) / 86_400_000L).coerceAtLeast(0)

    /** Entregados cuyo updatedAt cae en el mismo mes/año que now (UTC simplificado por días). */
    fun deliveredThisMonth(updatedAts: List<Long>, now: Long): Int {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = now }
        val month = cal.get(java.util.Calendar.MONTH); val year = cal.get(java.util.Calendar.YEAR)
        return updatedAts.count {
            val c = java.util.Calendar.getInstance().apply { timeInMillis = it }
            c.get(java.util.Calendar.MONTH) == month && c.get(java.util.Calendar.YEAR) == year
        }
    }

    fun averageDeliveryDays(pairs: List<Pair<Long, Long>>): Double? =
        pairs.filter { it.second >= it.first }
            .takeIf { it.isNotEmpty() }
            ?.map { (it.second - it.first) / 86_400_000.0 }?.average()

    fun mostUsedCarrier(carrierIds: List<String>): String? =
        carrierIds.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

    fun deliveriesLast7Days(updatedAts: List<Long>, now: Long): Int =
        updatedAts.count { it in (now - 7 * 86_400_000L)..now }

    fun parseReminders(raw: String): Map<Long, Long> =
        raw.split(';').mapNotNull { part ->
            val kv = part.split('=', limit = 2)
            if (kv.size != 2) null
            else {
                val id = kv[0].trim().toLongOrNull(); val day = kv[1].trim().toLongOrNull()
                if (id == null || day == null) null else id to day
            }
        }.toMap()

    fun encodeReminders(map: Map<Long, Long>): String =
        map.entries.joinToString(";") { "${it.key}=${it.value}" }

    fun isQuietHour(hour: Int, start: Int, end: Int): Boolean =
        if (start == end) false
        else if (start < end) hour in start until end
        else hour >= start || hour < end
}
