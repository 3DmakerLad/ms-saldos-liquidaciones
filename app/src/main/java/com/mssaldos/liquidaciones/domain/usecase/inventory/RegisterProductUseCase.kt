package com.mssaldos.liquidaciones.domain.usecase.inventory

import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.repository.ProductRepository
import java.time.Clock
import javax.inject.Inject

/**
 * Valida los datos de una prenda nueva y la registra como Disponible.
 * [costCents] es opcional (0 = costo no registrado); sirve para estimar la ganancia al vender.
 */
class RegisterProductUseCase @Inject constructor(
    private val productRepository: ProductRepository,
    private val clock: Clock
) {
    suspend operator fun invoke(
        code: String,
        description: String,
        basePriceCents: Long,
        origin: Origin,
        costCents: Long = 0L
    ): Result<Product> {
        val cleanCode = code.trim()
        val cleanDescription = description.trim()
        return when {
            cleanCode.isEmpty() ->
                Result.failure(IllegalArgumentException("El código es obligatorio."))

            cleanDescription.isEmpty() ->
                Result.failure(IllegalArgumentException("La descripción es obligatoria."))

            basePriceCents <= 0 ->
                Result.failure(IllegalArgumentException("El precio base debe ser mayor a 0."))

            costCents < 0 ->
                Result.failure(IllegalArgumentException("El costo no puede ser negativo."))

            else -> productRepository.register(
                code = cleanCode,
                description = cleanDescription,
                basePriceCents = basePriceCents,
                origin = origin,
                entryAt = clock.millis(),
                costCents = costCents
            )
        }
    }
}
