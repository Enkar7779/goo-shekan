package com.example.game

object PersianFormat {
    private val digits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun toFa(value: Int): String {
        val raw = value.toString()
        val sb = StringBuilder(raw.length)
        for (i in raw.indices) {
            val c = raw[i]
            if (c in '0'..'9') {
                sb.append(digits[c - '0'])
            } else {
                sb.append(c)
            }
        }
        return sb.toString()
    }

    fun toFaTwoDigits(value: Int): String {
        return if (value < 10) {
            "${digits[0]}${digits[value.coerceAtLeast(0)]}"
        } else {
            toFa(value)
        }
    }

    fun toFaPercent(progress: Float): String {
        val pct = (progress.coerceIn(0f, 1f) * 100f).toInt()
        return "${toFa(pct)}٪"
    }
}
