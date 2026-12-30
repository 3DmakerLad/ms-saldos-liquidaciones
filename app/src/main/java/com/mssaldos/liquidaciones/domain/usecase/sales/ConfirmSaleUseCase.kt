package com.mssaldos.liquidaciones.domain.usecase.sales

import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.PaymentMethod
import com.mssaldos.liquidaciones.domain.model.SaleDraftItem
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.repository.ConfirmSaleResult
import com.mssaldos.liquidaciones.domain.repository.SaleRepository
import java.time.Clock
import javax.inject.Inject

/**
 * Valida la venta antes de confirmarla:
 *  - Debe haber al menos una prenda y ningún precio negativo.
 *  - Si el pago es en efectivo ([PaymentMethod.CASH]), el efectivo recibido debe cubrir el total
 *    (control de caja para dar suelto/vuelto). Por transferencia no se pide efectivo.
 * Luego delega en el repositorio, que descuenta el stock dentro de una transacción Room.
 */
class ConfirmSaleUseCase @Inject constructor(
    private val saleRepository: SaleRepository,
    private val clock: Clock
) {
    suspend operator fun invoke(
        seller: User,
        items: List<SaleDraftItem>,
        cashReceivedCents: Long,
        paymentMethod: PaymentMethod = PaymentMethod.CASH
    ): ConfirmSaleResult {
        if (items.isEmpty()) {
            return ConfirmSaleResult.Error("Agrega al menos una prenda a la venta.")
        }
        if (items.any { it.salePriceCents < 0 }) {
            return ConfirmSaleResult.Error("El precio de venta no puede ser negativo.")
        }
        if (items.map { it.productId }.distinct().size != items.size) {
            return ConfirmSaleResult.Error("Hay una prenda repetida en la venta.")
        }

        val totalCents = SaleMath.totals(items).totalCents
        val cashForSale = if (paymentMethod == PaymentMethod.CASH) {
            if (!SaleMath.isCashEnough(totalCents, cashReceivedCents)) {
                val missing = SaleMath.missingCents(totalCents, cashReceivedCents)
                return ConfirmSaleResult.Error("El efectivo recibido no alcanza. Faltan ${Money.format(missing)}.")
            }
            cashReceivedCents
        } else {
            0L
        }

        return saleRepository.confirmSale(
            seller = seller,
            items = items,
            paymentMethod = paymentMethod,
            cashReceivedCents = cashForSale,
            now = clock.millis()
        )
    }
}
