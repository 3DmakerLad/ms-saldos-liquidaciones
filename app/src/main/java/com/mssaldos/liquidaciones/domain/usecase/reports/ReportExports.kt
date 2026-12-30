package com.mssaldos.liquidaciones.domain.usecase.reports

import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.SaleItem
import com.mssaldos.liquidaciones.domain.model.SaleStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Genera textos de reporte listos para compartir (WhatsApp, etc.) o exportar a CSV/Excel.
 * Funciones puras y testeables; no dependen de Android.
 */
object ReportExports {

    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

    /** Resumen del día para compartir por WhatsApp u otra app de mensajes. */
    fun dailySummaryText(report: ReportSummary, nowMillis: Long, zone: ZoneId): String {
        val zonedNow = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val today = report.today
        val totalItems = report.allTime.itemsCount
        val sb = StringBuilder()
        sb.appendLine("📊 *MS Saldos y Liquidaciones*")
        sb.appendLine("Resumen del ${dateFormatter.format(zonedNow)} · ${timeFormatter.format(zonedNow)}")
        sb.appendLine()
        sb.appendLine("💰 *Ventas de hoy:* ${Money.format(today.totalCents)}")
        sb.appendLine("• ${today.salesCount} ${if (today.salesCount == 1) "venta" else "ventas"} · " +
            "${today.itemsCount} ${if (today.itemsCount == 1) "prenda" else "prendas"}")
        sb.appendLine("• Efectivo: ${Money.format(today.cashCents)}")
        sb.appendLine("• Transferencia: ${Money.format(today.transferCents)}")
        sb.appendLine()
        sb.appendLine("🧾 *Caja de hoy*")
        sb.appendLine("• Fondo de caja: ${Money.format(report.cashFundCents)}")
        sb.appendLine("• Ventas en efectivo: ${Money.format(report.cashSalesTodayCents)}")
        sb.appendLine("• Efectivo esperado en caja: ${Money.format(report.expectedCashTodayCents)}")
        if (report.transferSalesTodayCents > 0L) {
            sb.appendLine("• Ventas por transferencia: ${Money.format(report.transferSalesTodayCents)} (no suman a la caja)")
        }
        sb.appendLine()
        sb.appendLine("📈 *Ganancia estimada*")
        sb.appendLine("• Hoy: ${Money.format(report.profitTodayCents)}")
        sb.appendLine("• Histórico: ${Money.format(report.profitAllTimeCents)}")
        if (totalItems > 0) {
            sb.appendLine("  (calculada con ${report.itemsWithCostCount} de $totalItems prendas vendidas con costo registrado)")
        }
        sb.appendLine()
        sb.appendLine("👕 *Stock:* ${report.stockAvailable} disponibles · ${report.stockSold} vendidas")
        if (report.voidedSalesCount > 0) {
            sb.appendLine("🔁 Ventas anuladas (no suman): ${report.voidedSalesCount} · ${Money.format(report.voidedTotalCents)}")
        }
        return sb.toString().trimEnd()
    }

    /**
     * CSV de ventas para abrir en Excel: una fila por prenda vendida (cada prenda es una unidad).
     * Incluye todas las ventas, también las anuladas (marcadas como "Anulada" para excluirlas).
     * Columnas: Venta, Fecha, Hora, Estado, Forma de pago, Vendedor, Código, Descripción, Origen,
     * Precio base USD, Precio final USD, Costo USD, Ganancia USD, Efectivo recibido USD,
     * Vuelto USD, Motivo de anulación.
     */
    fun salesCsv(sales: List<Sale>, saleItems: List<SaleItem>, zone: ZoneId): String {
        val itemsBySale = saleItems.groupBy { it.saleId }
        val sb = StringBuilder()
        sb.appendLine(
            listOf(
                "Venta", "Fecha", "Hora", "Estado", "Forma de pago", "Vendedor",
                "Codigo", "Descripcion", "Origen",
                "Precio base USD", "Precio final USD", "Costo USD", "Ganancia USD",
                "Efectivo recibido USD", "Vuelto USD", "Motivo anulacion"
            ).joinToString(",") { csvField(it) }
        )
        sales.sortedWith(compareBy<Sale> { it.createdAt }.thenBy { it.id }).forEach { sale ->
            val zoned = Instant.ofEpochMilli(sale.createdAt).atZone(zone)
            val date = dateFormatter.format(zoned)
            val time = timeFormatter.format(zoned)
            val items = itemsBySale[sale.id].orEmpty()
            if (items.isEmpty()) {
                sb.appendLine(
                    saleRow(
                        sale = sale, date = date, time = time,
                        code = "", description = "", origin = "",
                        baseCents = sale.totalCents, finalCents = sale.totalCents,
                        costCents = 0L, hasCost = false
                    )
                )
            } else {
                items.forEach { item ->
                    sb.appendLine(
                        saleRow(
                            sale = sale, date = date, time = time,
                            code = item.code, description = item.description, origin = item.origin.label,
                            baseCents = item.basePriceCents, finalCents = item.salePriceCents,
                            costCents = item.costCents, hasCost = item.costCents > 0L
                        )
                    )
                }
            }
        }
        return sb.toString().trimEnd()
    }

    private fun saleRow(
        sale: Sale,
        date: String,
        time: String,
        code: String,
        description: String,
        origin: String,
        baseCents: Long,
        finalCents: Long,
        costCents: Long,
        hasCost: Boolean
    ): String {
        val isCash = sale.isCash
        val profitCents = if (hasCost) finalCents - costCents else null
        return listOf(
            sale.id.toString(),
            date,
            time,
            sale.status.label,
            sale.paymentMethod.label,
            sale.sellerName,
            code,
            description,
            origin,
            Money.formatPlain(baseCents),
            Money.formatPlain(finalCents),
            if (hasCost) Money.formatPlain(costCents) else "",
            profitCents?.let { Money.formatPlain(it) } ?: "",
            if (isCash) Money.formatPlain(sale.cashReceivedCents) else "",
            if (isCash) Money.formatPlain(sale.changeCents) else "",
            if (sale.status == SaleStatus.VOIDED) sale.voidReason.orEmpty() else ""
        ).joinToString(",") { csvField(it) }
    }

    /** Escapa un campo CSV: entre comillas si contiene coma, comillas o saltos de línea. */
    private fun csvField(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) "\"" + value.replace("\"", "\"\"") + "\"" else value
    }
}
