package com.mssaldos.liquidaciones.domain.model

/**
 * Codificador Code 128 (juego B, texto ASCII imprimible) para generar etiquetas imprimibles.
 * Devuelve el ancho en módulos de cada barra/espacio, empezando siempre por barra:
 * posiciones pares = barra, impares = espacio.
 */
object Code128 {

    private val PATTERNS = arrayOf(
        "212222", "222122", "222221", "121223", "121322", "131222", "122213", "122312",
        "132212", "221213", "221312", "231212", "112232", "122132", "122231", "113222",
        "123122", "123221", "223211", "221132", "221231", "213212", "223112", "312131",
        "311222", "321122", "321221", "312212", "322112", "322211", "212123", "212321",
        "232121", "111323", "131123", "131321", "112313", "132113", "132311", "211313",
        "231113", "231311", "112133", "112331", "132131", "113123", "113321", "133121",
        "313121", "211331", "231131", "213113", "213311", "213131", "311123", "311321",
        "331121", "312113", "312311", "332111", "314111", "221411", "431111", "111224",
        "111422", "121124", "121421", "141122", "141221", "112214", "112412", "122114",
        "122411", "142112", "142211", "241211", "221114", "413111", "241112", "134111",
        "111242", "121142", "121241", "114212", "124112", "124211", "411212", "421112",
        "421211", "212141", "214121", "412121", "111143", "111341", "131141", "114113",
        "114311", "411113", "411311", "113141", "114131", "311141", "411131", "211412",
        "211214", "211232", "2331112"
    )

    private const val START_B = 104
    private const val STOP = 106
    private const val MAX_LENGTH = 40

    /** Limpia el texto para que sea codificable en Code 128-B (ASCII 32..126). */
    fun sanitize(raw: String): String = raw
        .trim()
        .filter { it.code in 32..126 }
        .take(MAX_LENGTH)
        .ifEmpty { "0" }

    /** Anchos de barras y espacios (alternando barra, espacio, barra...) para [raw]. */
    fun encode(raw: String): List<Int> {
        val text = sanitize(raw)
        val values = text.map { it.code - 32 }
        val checksum = (START_B + values.mapIndexed { index, value -> value * (index + 1) }.sum()) % 103
        val widths = ArrayList<Int>()
        fun appendPattern(index: Int) {
            PATTERNS[index].forEach { char -> widths.add(char.digitToInt()) }
        }
        appendPattern(START_B)
        values.forEach { appendPattern(it) }
        appendPattern(checksum)
        appendPattern(STOP)
        return widths
    }
}
