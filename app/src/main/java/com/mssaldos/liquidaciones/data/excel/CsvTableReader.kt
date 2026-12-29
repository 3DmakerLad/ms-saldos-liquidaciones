package com.mssaldos.liquidaciones.data.excel

/**
 * Lector CSV/TSV mínimo y robusto:
 *  - Detecta el separador en la primera línea (coma, punto y coma o tabulador).
 *  - Soporta campos entre comillas dobles, comillas escapadas ("") y saltos de línea dentro de comillas.
 *  - Acepta finales de línea CRLF, LF o CR.
 */
object CsvTableReader {

    fun read(text: String): List<List<String>> {
        if (text.isEmpty()) return emptyList()
        val delimiter = detectDelimiter(text)
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        var fieldStarted = false

        fun endField() {
            row.add(field.toString())
            field.setLength(0)
            fieldStarted = false
        }

        fun endRow() {
            endField()
            rows.add(row)
            row = mutableListOf()
        }

        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> {
                        if (!fieldStarted && field.isEmpty()) {
                            inQuotes = true
                            fieldStarted = true
                        } else {
                            field.append(c)
                        }
                    }

                    delimiter -> endField()

                    '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') i++
                        endRow()
                    }

                    '\n' -> endRow()

                    else -> {
                        field.append(c)
                        fieldStarted = true
                    }
                }
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty() || fieldStarted) {
            endRow()
        }
        return rows
    }

    /** Cuenta separadores fuera de comillas en la primera línea con contenido y elige el más frecuente. */
    fun detectDelimiter(text: String): Char {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return ','
        var commas = 0
        var semicolons = 0
        var tabs = 0
        var inQuotes = false
        for (c in firstLine) {
            when {
                c == '"' -> inQuotes = !inQuotes
                inQuotes -> Unit
                c == ',' -> commas++
                c == ';' -> semicolons++
                c == '\t' -> tabs++
            }
        }
        return when {
            commas == 0 && semicolons == 0 && tabs == 0 -> ','
            commas >= semicolons && commas >= tabs -> ','
            semicolons >= tabs -> ';'
            else -> '\t'
        }
    }
}
