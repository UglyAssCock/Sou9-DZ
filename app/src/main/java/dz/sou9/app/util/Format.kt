package dz.sou9.app.util

import java.text.Normalizer
import java.util.Locale

private val nbsp = '\u202F'

/** 149900 -> "149 900 DA" */
fun formatDzd(amount: Long): String {
    val digits = amount.toString()
    val sb = StringBuilder()
    digits.forEachIndexed { i, c ->
        if (i > 0 && (digits.length - i) % 3 == 0) sb.append(nbsp)
        sb.append(c)
    }
    return "$sb DA"
}

/** "il y a 3 h", "il y a 2 j" */
fun formatAgo(epochMillis: Long, now: Long = System.currentTimeMillis()): String {
    val minutes = ((now - epochMillis) / 60_000).coerceAtLeast(0)
    return when {
        minutes < 1 -> "à l'instant"
        minutes < 60 -> "il y a $minutes min"
        minutes < 60 * 24 -> "il y a ${minutes / 60} h"
        else -> "il y a ${minutes / (60 * 24)} j"
    }
}

/** Lowercase, strip accents, collapse punctuation: used for local matching. */
fun normalizeForSearch(s: String): String =
    Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()
