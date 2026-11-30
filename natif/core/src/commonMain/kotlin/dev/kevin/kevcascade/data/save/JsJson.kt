package dev.kevin.kevcascade.data.save

/**
 * Écriture JSON identique à `JSON.stringify` de JavaScript pour les valeurs de la sauvegarde
 * (nombres au format JavaScript, mêmes échappements) : la somme de contrôle porte sur ce texte,
 * il doit être le même au caractère près sur le web et sur mobile.
 */
internal object JsJson {
    private const val HEX = "0123456789abcdef"
    private const val MAX_PLAIN_EXPONENT = 21
    private const val MIN_PLAIN_EXPONENT = -6

    fun quote(s: String): String {
        val sb = StringBuilder(s.length + 2)
        sb.append('"')
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c == '"' -> sb.append("\\\"")
                c == '\\' -> sb.append("\\\\")
                c == '\b' -> sb.append("\\b")
                c == '\u000C' -> sb.append("\\f")
                c == '\n' -> sb.append("\\n")
                c == '\r' -> sb.append("\\r")
                c == '\t' -> sb.append("\\t")
                c < ' ' -> sb.append(unicode(c))
                c.isHighSurrogate() && i + 1 < s.length && s[i + 1].isLowSurrogate() -> {
                    sb.append(c).append(s[i + 1])
                    i++
                }
                c.isSurrogate() -> sb.append(unicode(c))
                else -> sb.append(c)
            }
            i++
        }
        sb.append('"')
        return sb.toString()
    }

    private fun unicode(c: Char): String {
        val code = c.code
        return "\\u" + HEX[(code shr 12) and 0xf] + HEX[(code shr 8) and 0xf] + HEX[(code shr 4) and 0xf] + HEX[code and 0xf]
    }

    /** `String(n)` de JavaScript pour un nombre fini. */
    fun number(v: Double): String {
        require(v.isFinite()) { "Nombre non fini" }
        if (v == 0.0) return "0"
        if (v < 0) return "-" + number(-v)
        val (digits, n) = decompose(v)
        val k = digits.length
        return when {
            n in k..MAX_PLAIN_EXPONENT -> digits + "0".repeat(n - k)
            n in 1..MAX_PLAIN_EXPONENT -> digits.substring(0, n) + "." + digits.substring(n)
            n in (MIN_PLAIN_EXPONENT + 1)..0 -> "0." + "0".repeat(-n) + digits
            else -> {
                val e = n - 1
                val mant = if (k == 1) digits else digits[0] + "." + digits.substring(1)
                mant + "e" + (if (e >= 0) "+" else "-") + kotlin.math.abs(e)
            }
        }
    }

    /** Chiffres significatifs (sans zéros inutiles) et exposant n tels que v = 0.chiffres × 10^n. */
    private fun decompose(v: Double): Pair<String, Int> {
        val s = v.toString()
        val ePos = s.indexOfFirst { it == 'E' || it == 'e' }
        val mantissa = if (ePos >= 0) s.substring(0, ePos) else s
        val exp = if (ePos >= 0) s.substring(ePos + 1).toInt() else 0
        val dot = mantissa.indexOf('.')
        val intPart = if (dot >= 0) mantissa.substring(0, dot) else mantissa
        val fracPart = if (dot >= 0) mantissa.substring(dot + 1) else ""
        var all = intPart + fracPart
        var n = intPart.length + exp
        val lead = all.indexOfFirst { it != '0' }
        all = all.substring(lead)
        n -= lead
        return all.trimEnd('0') to n
    }
}
