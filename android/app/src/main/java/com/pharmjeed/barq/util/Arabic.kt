package com.pharmjeed.barq.util

/** Child-facing numbers use Arabic-Indic digits (٠١٢٣٤٥٦٧٨٩). */
fun arabicDigits(text: String): String {
    val sb = StringBuilder(text.length)
    for (ch in text) {
        if (ch in '0'..'9') sb.append('\u0660' + (ch - '0')) else sb.append(ch)
    }
    return sb.toString()
}

fun Int.ar(): String = arabicDigits(toString())

/** A number without a useless ".0", in Arabic-Indic digits. */
fun Double.ar(): String {
    val s = if (this == Math.floor(this) && !isInfinite()) toLong().toString() else toString()
    return arabicDigits(s)
}
