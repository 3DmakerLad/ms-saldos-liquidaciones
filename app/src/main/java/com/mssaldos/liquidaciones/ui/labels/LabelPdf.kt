package com.mssaldos.liquidaciones.ui.labels

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.mssaldos.liquidaciones.domain.model.Code128
import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.Product
import java.io.ByteArrayOutputStream
import java.util.Locale

/**
 * Genera un PDF tamaño A4 con etiquetas para las prendas indicadas.
 * Cada etiqueta incluye descripción, precio, código de barras Code 128 y el código en texto.
 * Pensado para guardar/imprimir desde el selector de archivos o cualquier app de impresión.
 */
object LabelPdf {

    // A4 en puntos (72 dpi): 595 x 842
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 24f
    private const val COLUMNS = 3
    private const val ROWS = 9
    private const val GAP = 8f

    fun build(products: List<Product>): ByteArray {
        val document = PdfDocument()
        val cellWidth = (PAGE_WIDTH - 2 * MARGIN - GAP * (COLUMNS - 1)) / COLUMNS
        val cellHeight = (PAGE_HEIGHT - 2 * MARGIN - GAP * (ROWS - 1)) / ROWS
        val descriptionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        val barPaint = Paint().apply { color = Color.BLACK }
        val borderPaint = Paint().apply {
            color = Color.rgb(190, 190, 190)
            style = Paint.Style.STROKE
            strokeWidth = 0.5f
        }

        val perPage = COLUMNS * ROWS
        val chunks = if (products.isEmpty()) emptyList() else products.chunked(perPage)
        chunks.forEachIndexed { pageIndex, pageProducts ->
            val page = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
            )
            val canvas = page.canvas
            pageProducts.forEachIndexed { index, product ->
                val column = index % COLUMNS
                val row = index / COLUMNS
                val left = MARGIN + column * (cellWidth + GAP)
                val top = MARGIN + row * (cellHeight + GAP)
                drawLabel(
                    canvas = canvas,
                    left = left,
                    top = top,
                    width = cellWidth,
                    height = cellHeight,
                    product = product,
                    descriptionPaint = descriptionPaint,
                    pricePaint = pricePaint,
                    codePaint = codePaint,
                    barPaint = barPaint,
                    borderPaint = borderPaint
                )
            }
            document.finishPage(page)
        }

        val out = ByteArrayOutputStream()
        document.writeTo(out)
        document.close()
        return out.toByteArray()
    }

    private fun drawLabel(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        product: Product,
        descriptionPaint: Paint,
        pricePaint: Paint,
        codePaint: Paint,
        barPaint: Paint,
        borderPaint: Paint
    ) {
        val pad = 5f
        canvas.drawRect(left, top, left + width, top + height, borderPaint)

        // Descripción (máximo 2 líneas)
        val description = product.description.uppercase(Locale.ROOT)
        val maxTextWidth = width - pad * 2
        val lines = wrapText(description, descriptionPaint, maxTextWidth, 2)
        var y = top + pad + 8f
        lines.forEach { line ->
            canvas.drawText(line, left + pad, y, descriptionPaint)
            y += 9.5f
        }

        // Precio
        val price = Money.format(product.basePriceCents)
        canvas.drawText(price, left + pad, top + height - 17f, pricePaint)

        // Barras Code 128
        val code = Code128.sanitize(product.code)
        val widths = Code128.encode(code)
        val totalModules = widths.sum().coerceAtLeast(1)
        val barcodeLeft = left + pad
        val barcodeWidth = width - pad * 2
        val module = barcodeWidth / totalModules
        val barcodeTop = top + 28f
        val barcodeHeight = (height - 46f).coerceAtLeast(14f)
        var x = barcodeLeft
        var isBar = true
        widths.forEach { w ->
            val barWidth = w * module
            if (isBar) {
                canvas.drawRect(x, barcodeTop, x + barWidth, barcodeTop + barcodeHeight, barPaint)
            }
            x += barWidth
            isBar = !isBar
        }

        // Código en texto
        canvas.drawText(code, left + width / 2f, top + height - 5f, codePaint)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        if (paint.measureText(text) <= maxWidth) return listOf(text)
        val words = text.split(" ").filter { it.isNotEmpty() }
        val lines = ArrayList<String>()
        var current = ""
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (lines.size == maxLines - 1) {
                    current = candidate
                    break
                }
                if (current.isNotEmpty()) lines.add(current)
                current = word
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) lines.add(current)
        if (lines.isNotEmpty()) {
            lines[lines.lastIndex] = ellipsize(lines.last(), paint, maxWidth)
        }
        return lines
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var value = text
        while (value.length > 1 && paint.measureText("$value…") > maxWidth) {
            value = value.dropLast(1)
        }
        return "$value…"
    }
}
