package com.mssaldos.liquidaciones.domain.usecase.reports

import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.PaymentMethod
import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.SaleItem
import com.mssaldos.liquidaciones.domain.model.SaleStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Pruebas de los textos exportables: CSV de ventas y resumen para compartir. */
class ReportExportsTest {

    private val zone = ZoneOffset.UTC
    private val createdAt = LocalDateTime.of(2026, 1, 14, 10, 30).toInstant(ZoneOffset.UTC).toEpochMilli()

    private val cashSale = Sale(
        id = 1, createdAt = createdAt, sellerUserId = 2, sellerName = "Empleado",
        totalCents = 3_000, itemsCount = 1, cashReceivedCents = 5_000, changeCents = 2_000,
        paymentMethod = PaymentMethod.CASH
    )
    private val voidedTransferSale = Sale(
        id = 2, createdAt = createdAt + 3_600_000, sellerUserId = 2, sellerName = "Empleado",
        totalCents = 4_000, itemsCount = 1, cashReceivedCents = 0, changeCents = 0,
        paymentMethod = PaymentMethod.TRANSFER,
        status = SaleStatus.VOIDED, voidedAt = createdAt + 4_000_000,
        voidedByName = "Administrador", voidReason = "Error de cobro"
    )

    private val items = listOf(
        SaleItem(
            id = 1, saleId = 1, productId = 10, code = "MSA001",
            description = "Casaca, jean \"azul\"", origin = Origin.MS_STORE,
            basePriceCents = 3_500, salePriceCents = 3_000, costCents = 1_200,
            priceChanged = true, priceChangedByUserId = 2, priceChangedByName = "Empleado"
        ),
        SaleItem(
            id = 2, saleId = 2, productId = 11, code = "REDI-77",
            description = "Polo negro", origin = Origin.REDI_STORE,
            basePriceCents = 4_000, salePriceCents = 4_000, costCents = 0,
            priceChanged = false, priceChangedByUserId = null, priceChangedByName = null
        )
    )

    @Test
    fun salesCsv_includesPaymentMethodProfitEscapingAndVoidedReason() {
        val csv = ReportExports.salesCsv(listOf(voidedTransferSale, cashSale), items, zone)
        val lines = csv.lines()

        assertTrue(lines.first().contains("Forma de pago"))
        assertTrue(lines.first().contains("Ganancia USD"))
        assertTrue(lines.first().contains("Precio venta USD"))
        assertTrue(lines.first().contains("Motivo anulacion"))
        assertTrue(!lines.first().contains("Vuelto"))
        assertTrue(lines[1].contains("Efectivo"))
        assertTrue(lines[1].contains("18.00")) // ganancia 30.00 - 12.00
        assertTrue(lines[1].contains("\"Casaca, jean \"\"azul\"\"\""))
        assertTrue(lines[2].contains("Anulada"))
        assertTrue(lines[2].contains("Transferencia"))
        assertTrue(lines[2].contains("Error de cobro"))
        // La venta por transferencia no tiene costo ni ganancia; solo el motivo de anulación.
        assertTrue(lines[2].contains(",,,Error de cobro"))
    }

    @Test
    fun dailySummary_mentionsTransfersVoidsAndProfit() {
        val report = ReportCalculator.build(
            products = emptyList(),
            sales = listOf(cashSale, voidedTransferSale),
            saleItems = items,
            cashFundCents = 10_000,
            nowMillis = createdAt + 5_000_000,
            zone = zone
        )
        val text = ReportExports.dailySummaryText(report, createdAt + 5_000_000, zone)

        assertTrue(text.contains("MS Saldos y Liquidaciones"))
        assertTrue(text.contains("Efectivo esperado en caja"))
        assertTrue(text.contains("130.00")) // fondo 100 + 30 en efectivo
        assertTrue(text.contains("Ventas anuladas"))
        assertTrue(text.contains("Error de cobro").not())
        assertTrue(text.contains("Ganancia estimada"))
        assertFalse(text.contains("Efectivo: \$0.00"))
    }
}
