package com.mssaldos.liquidaciones.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * Utilidades de dinero. Todos los importes se guardan en **centavos** (Long) para evitar
 * errores de redondeo. La moneda del local es el dólar (USD) y se muestra como "$ 35.00".
 */
object Money {

    private val usdFormat: NumberFormat = NumberFormat.getCurrencyInstance(Locale.US)
    private val currencyRegex = Regex("^[0-9]+(\\.[0-9]+)?$")
    private val dottedThousandsOnlyRegex = Regex("^\\d{1,3}(\\.\\d{3})+$")
    private val commaGroupsDotDecimalRegex = Regex("^\\d{1,3}(,\\d{3})+\\.\\d+$")
    private val dotGroupsCommaDecimalRegex = Regex("^\\d{1,3}(\\.\\d{3})+,\\d+$")

    /** Formatea centavos como moneda: 3500 -> "$35.00". */
    fun format(cents: Long): String = synchronized(usdFormat) {
        usdFormat.format(BigDecimal.valueOf(cents, 2))
    }

    /** Formato sin símbolo de moneda para editar en campos de texto: 3500 -> "35.00". */
    fun formatPlain(cents: Long): String = BigDecimal.valueOf(cents, 2).toPlainString()

    /**
     * Convierte un texto escrito por el usuario o leído de un Excel/CSV a centavos.
     *
     * Acepta: "35", "35.5", "35.50", "35,50", "$ 35.00", "US$ 35", "S/ 35", "1,234.50", "1.500,25".
     * Reglas:
     *  - Si vienen punto y coma, el último separador es el decimal.
     *  - Si solo viene coma: 3 dígitos después => separador de miles ("1,500" = 1500);
     *    en otro caso es coma decimal ("35,50" = 35.50).
     *  - Si solo viene punto: es decimal ("35.5" = 35.50); varios puntos solo se aceptan como
     *    separadores de miles con grupos de 3 dígitos ("1.234.567" = 1234567).
     *  - Separadores mal formados ("35.5.5.5", "1,23,4") se rechazan.
     * Devuelve `null` si el texto no es un monto válido o es negativo.
     */
    fun parseToCents(raw: String?): Long? {
        if (raw == null) return null
        var s = raw.trim()
        if (s.isEmpty()) return null

        // Quitar símbolos de moneda y espacios.
        s = s.replace("US$", "", ignoreCase = true)
            .replace("USD", "", ignoreCase = true)
            .replace("S/.", "", ignoreCase = true)
            .replace("S/", "", ignoreCase = true)
            .replace("$", "")
            .replace(" ", "")
            .replace("\u00A0", "")
        if (s.isEmpty() || s.startsWith("-") || s.startsWith("+")) return null

        val hasComma = s.contains(',')
        val hasDot = s.contains('.')
        val normalized: String = when {
            hasComma && hasDot -> {
                val lastComma = s.lastIndexOf(',')
                val lastDot = s.lastIndexOf('.')
                if (lastComma > lastDot) {
                    if (!dotGroupsCommaDecimalRegex.matches(s)) return null
                    s.replace(".", "").replace(',', '.')
                } else {
                    if (!commaGroupsDotDecimalRegex.matches(s)) return null
                    s.replace(",", "")
                }
            }

            hasComma -> {
                val last = s.lastIndexOf(',')
                val before = s.substring(0, last)
                val after = s.substring(last + 1)
                val isThousands = after.length == 3 &&
                    before.isNotEmpty() &&
                    before.all { it.isDigit() || it == ',' } &&
                    after.all { it.isDigit() }
                if (isThousands) {
                    s.replace(",", "")
                } else {
                    if (before.contains(',')) return null
                    before + "." + after
                }
            }

            hasDot -> {
                val parts = s.split('.')
                if (parts.size > 2) {
                    if (!dottedThousandsOnlyRegex.matches(s)) return null
                    s.replace(".", "")
                } else {
                    s
                }
            }

            else -> s
        }

        if (!currencyRegex.matches(normalized)) return null
        return try {
            BigDecimal(normalized)
                .setScale(2, RoundingMode.HALF_UP)
                .movePointRight(2)
                .longValueExact()
        } catch (e: Exception) {
            null
        }
    }
}
