package com.mssaldos.liquidaciones.data.local

import androidx.room.TypeConverter
import com.mssaldos.liquidaciones.domain.model.BackupAction
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.PaymentMethod
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.SaleStatus
import com.mssaldos.liquidaciones.domain.model.UserRole

/** Convierte los enums del dominio a texto para SQLite (los nombres son estables). */
class Converters {
    @TypeConverter
    fun fromUserRole(value: UserRole): String = value.name

    @TypeConverter
    fun toUserRole(value: String): UserRole = UserRole.valueOf(value)

    @TypeConverter
    fun fromOrigin(value: Origin): String = value.name

    @TypeConverter
    fun toOrigin(value: String): Origin = Origin.valueOf(value)

    @TypeConverter
    fun fromProductStatus(value: ProductStatus): String = value.name

    @TypeConverter
    fun toProductStatus(value: String): ProductStatus = ProductStatus.valueOf(value)

    @TypeConverter
    fun fromBackupAction(value: BackupAction): String = value.name

    @TypeConverter
    fun toBackupAction(value: String): BackupAction = BackupAction.valueOf(value)

    @TypeConverter
    fun fromPaymentMethod(value: PaymentMethod): String = value.name

    @TypeConverter
    fun toPaymentMethod(value: String): PaymentMethod = PaymentMethod.valueOf(value)

    @TypeConverter
    fun fromSaleStatus(value: SaleStatus): String = value.name

    @TypeConverter
    fun toSaleStatus(value: String): SaleStatus = SaleStatus.valueOf(value)
}
