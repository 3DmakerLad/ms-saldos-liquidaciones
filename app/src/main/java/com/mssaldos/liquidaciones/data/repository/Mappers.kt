package com.mssaldos.liquidaciones.data.repository

import com.mssaldos.liquidaciones.data.local.entity.BackupEntity
import com.mssaldos.liquidaciones.data.local.entity.CashCountEntity
import com.mssaldos.liquidaciones.data.local.entity.PriceHistoryEntity
import com.mssaldos.liquidaciones.data.local.entity.ProductEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleItemEntity
import com.mssaldos.liquidaciones.data.local.entity.UserEntity
import com.mssaldos.liquidaciones.domain.model.BackupRecord
import com.mssaldos.liquidaciones.domain.model.CashCount
import com.mssaldos.liquidaciones.domain.model.PriceChange
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.SaleItem
import com.mssaldos.liquidaciones.domain.model.User

/** Conversiones entre entidades Room (data) y modelos de dominio. */

fun UserEntity.toDomain(): User = User(
    id = id,
    username = username,
    displayName = displayName,
    role = role,
    isActive = isActive
)

fun ProductEntity.toDomain(): Product = Product(
    id = id,
    code = code,
    description = description,
    basePriceCents = basePriceCents,
    costCents = costCents,
    origin = origin,
    status = status,
    entryAt = entryAt,
    soldAt = soldAt,
    saleId = saleId
)

fun SaleEntity.toDomain(): Sale = Sale(
    id = id,
    createdAt = createdAt,
    sellerUserId = sellerUserId,
    sellerName = sellerName,
    totalCents = totalCents,
    itemsCount = itemsCount,
    cashReceivedCents = cashReceivedCents,
    changeCents = changeCents,
    paymentMethod = paymentMethod,
    status = status,
    voidedAt = voidedAt,
    voidedByName = voidedByName,
    voidReason = voidReason
)

fun SaleItemEntity.toDomain(): SaleItem = SaleItem(
    id = id,
    saleId = saleId,
    productId = productId,
    code = code,
    description = description,
    origin = origin,
    basePriceCents = basePriceCents,
    salePriceCents = salePriceCents,
    costCents = costCents,
    priceChanged = priceChanged,
    priceChangedByUserId = priceChangedByUserId,
    priceChangedByName = priceChangedByName
)

fun CashCountEntity.toDomain(): CashCount = CashCount(
    id = id,
    createdAt = createdAt,
    countedByUserId = countedByUserId,
    countedByName = countedByName,
    expectedCents = expectedCents,
    countedCents = countedCents,
    differenceCents = differenceCents,
    note = note
)

fun PriceHistoryEntity.toDomain(): PriceChange = PriceChange(
    id = id,
    productId = productId,
    code = code,
    description = description,
    oldPriceCents = oldPriceCents,
    newPriceCents = newPriceCents,
    source = source,
    changedByUserId = changedByUserId,
    changedByName = changedByName,
    changedAt = changedAt
)

fun BackupEntity.toDomain(): BackupRecord = BackupRecord(
    id = id,
    fileName = fileName,
    location = location,
    action = action,
    sizeBytes = sizeBytes,
    createdAt = createdAt,
    createdByUserId = createdByUserId,
    createdByName = createdByName
)
