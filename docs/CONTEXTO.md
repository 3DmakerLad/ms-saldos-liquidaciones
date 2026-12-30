# Contexto del proyecto — MS Saldos y Liquidaciones

Documento breve de decisiones para mantener el rumbo del desarrollo. El detalle de uso está en el [`README.md`](../README.md).

## 1. Problema y alcance

Tienda de ropa de liquidación con dos orígenes de mercadería (**MS Store** y **Redi Store**). Se necesita controlar:

- qué prendas hay disponibles (una prenda = una unidad, con código de barras único),
- qué se vendió, a qué precio final, quién lo vendió y cuándo,
- el efectivo en caja (fondo de caja para suelto + ventas en efectivo del día) y los arqueos,
- la ganancia estimada (precio final − costo, cuando hay costo registrado),
- respaldo local de la información.

**Fuera de alcance:** facturación electrónica, impuestos, pagos con tarjeta/mixtos/crédito, multiusuario en red, Google Drive (Fase 2) y firma propia del APK.

## 2. Decisiones cerradas

| Tema | Decisión |
|---|---|
| Moneda | USD (`$`), importes en centavos (`Long`). |
| Precios | El precio base es el **precio de etiqueta (solo referencia)**. Al vender, ambos roles ingresan el **precio de venta real** por prenda (ej.: etiqueta $30 → venta $28), igual para efectivo y transferencia; se registra quién lo ingresó (nombre + id + rol) por ítem. El precio de etiqueta en el inventario no cambia. **Costo opcional** (`costCents`, se fija al registrar/editar por el admin); la ganancia solo se calcula con ítems de costo > 0. Los cambios de precio/costo y precios de venta quedan en `price_history`. |
| Códigos | Alfanuméricos, longitud variable, únicos, se comparan con `trim()`. La app imprime etiquetas PDF A4 con **Code 128** (juego B) + precio + descripción; la cámara acepta todos los formatos. |
| Roles | **Administrador:** todo. **Empleado:** registrar entradas, vender/ajustar precio, verificar códigos, ver stock; sin editar/eliminar prendas, sin importar Excel, sin reportes, sin ajustes/usuarios/respaldos. Validación en UI y en repositorios. |
| Entrada | Cámara (CameraX + ML Kit offline), lector Bluetooth HID, manual o importación Excel/CSV. |
| Venta | Carrito por escaneo, sin prendas repetidas; confirmación atómica en Room que revalida disponibilidad y descuenta stock (pasa a `SOLD`). Formas de pago **efectivo** y **transferencia**, ambas cobran exactamente el total del carrito (precio de venta ingresado): **no se manejan vueltos**. En efectivo el total suma a la caja (`cashReceivedCents = total`, `changeCents = 0`); en transferencia los campos de efectivo quedan en 0 y no suma a la caja. Se guarda el costo del ítem al vender. |
| Anulación | Solo administrador, con motivo obligatorio. La venta pasa a `VOIDED` (se conserva con quién/cuándo/motivo), las prendas vuelven a `AVAILABLE` y deja de sumar a totales, caja y ganancia. |
| Verificador | `NotFound` / `Available` (datos + precio base) / `Sold` (datos + precio final, vendedor, fecha de venta). |
| Reportes | Solo administrador. Hoy, semana (lunes a hoy), mes (día 1 a hoy), histórico; métodos de pago; stock y ventas por origen; caja de hoy; ganancia; compartir resumen (texto) y exportar CSV (SAF); ventas recientes con anulación; prendas vendidas con búsqueda. |
| Caja | `cashFundCents` configurable. `efectivo esperado hoy = fondo + ventas en efectivo de hoy` (suma de totales cobrados en efectivo; el vuelto ya está descontado; transferencias y anuladas no suman). **Arqueo:** efectivo contado vs. esperado, con diferencia (sobrante/faltante), nota y quién contó; no modifica el esperado. |
| Importación | Columnas `codigo`, `descripcion`, `precio_base`, `origen` (opcional; si falta se usa el origen por defecto). Duplicados: se omiten por defecto; opción “actualizar existentes” solo para prendas disponibles (nunca vendidas). Filas inválidas: se listan y no se importan. `.xlsx` y `.csv`/`.txt`; `.xls` rechazado. Máx. 15 MB. |
| Respaldo | JSON legible vía SAF (exportar/importar). `schemaVersion = 1` compatible con respaldos viejos (defaults: efectivo, completada, costo 0, sin arqueos/historial). Incluye usuarios (hash PBKDF2 + salt, sin contraseñas), prendas (con costo), ventas (forma de pago, estado/anulación), detalle, fondo de caja, arqueos e historial de precios. Importar reemplaza todo en transacción y cierra sesión. Copia automática diaria local con WorkManager en `files/respaldos/auto_ultimo.json`. Solo administrador. |
| Sesión | En memoria (`SessionManager`); la app muestra una animación de inicio (~2 s) y luego Login (sin credenciales visibles). Al restaurar respaldo o cerrar sesión se limpia la pila y se vuelve a Login con aviso. |
| Usuarios seed | `admin` / `admin123` (Administrador), `empleado` / `empleado123` (Empleado). Documentados en README; cambiar en producción. |
| Contraseñas | PBKDF2-HMAC-SHA256, 120 000 iteraciones, salt 16 bytes, clave 256 bits (`PasswordHasher`). |

## 3. Stack y versiones

- Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9, KSP 2.0.21-1.0.28, JDK 17.
- Compose BOM 2024.12.01 + Material 3 + `material-icons-extended`, Navigation Compose 2.8.5.
- Hilt 2.52, Hilt Work 1.2.0, Room 2.6.1, DataStore 1.1.1, WorkManager 2.10.0.
- CameraX 1.4.1, ML Kit barcode-scanning 17.3.0 (modelo incluido en el APK).
- Desugaring 2.1.3; `minSdk 26`, `compileSdk/targetSdk 35`, `applicationId com.mssaldos.liquidaciones`.
- Sin dependencia de red. `WorkManagerInitializer` por defecto se desactiva en el manifest porque Hilt provee la configuración (`MsApplication : Configuration.Provider`).

## 4. Modelo de datos (Room v2, migración explícita 1→2)

- **users**: `id`, `username` (único), `displayName`, `role` (`ADMIN`/`EMPLOYEE`), `passwordHash`, `salt`, `isActive`, `createdAt`.
- **products**: `id`, `code` (único), `description`, `basePriceCents`, `costCents` (default 0), `origin` (`MS_STORE`/`REDI_STORE`), `status` (`AVAILABLE`/`SOLD`), `entryAt`, `createdAt`, `updatedAt`, `soldAt?`, `saleId?`.
- **sales**: `id`, `createdAt`, `sellerUserId`, `sellerName`, `totalCents`, `itemsCount`, `cashReceivedCents`, `changeCents`, `paymentMethod` (`CASH` default/`TRANSFER`), `status` (`COMPLETED` default/`VOIDED`), `voidedAt?`, `voidedByName?`, `voidReason?`.
- **sale_items**: `id`, `saleId` (FK CASCADE), `productId` (FK RESTRICT), `code`, `description`, `origin`, `basePriceCents`, `salePriceCents`, `costCents` (default 0), `priceChanged`, `priceChangedByUserId?`, `priceChangedByName?`; único por `(saleId, productId)`.
- **cash_counts**: `id`, `createdAt`, `expectedCents`, `countedCents`, `differenceCents`, `note?`, `countedByUserId`, `countedByName`.
- **price_history**: `id`, `productId`, `code`, `description`, `oldPriceCents`, `newPriceCents`, `source` (`EDIT`/`SALE`/`COST`), `changedByUserId?`, `changedByName`, `changedAt`.
- **backups**: historial de exportaciones/importaciones y copias automáticas (`fileName`, `location`, `action`, `sizeBytes`, `createdAt`, `createdByUserId?`, `createdByName?`).
- **settings** (DataStore Preferences): `cashFundCents`, `cashFundUpdatedAt`, `lastAutoBackupAt`.

## 5. Lógica pura (testeable sin Android)

- `domain/model/Money.kt`: formato y parseo de montos.
- `domain/usecase/inventory/VerifyCodeUseCase.kt`: resolutor de códigos.
- `domain/usecase/sales/SaleMath.kt`: totales, vuelto, faltante, efectivo esperado.
- `domain/usecase/sales/ConfirmSaleUseCase.kt`: validaciones previas y delegación.
- `domain/usecase/sales/SaleStockPolicy.kt`: validación de disponibilidad y descuento de stock (usado por `SaleRepositoryImpl` dentro de la transacción).
- `domain/usecase/inventory/BuildImportPreviewUseCase.kt` / `ImportProductsUseCase.kt`: vista previa e importación.
- `domain/usecase/reports/ReportCalculator.kt`: reportes, métodos de pago, anuladas, caja y ganancia.
- `domain/usecase/reports/ReportExports.kt`: resumen del día para compartir y CSV de ventas.
- `domain/model/Code128.kt`: codificador Code 128-B para etiquetas.
- `data/backup/BackupCodec.kt`: serialización JSON del respaldo (con defaults para archivos viejos).
- `data/excel/*`: parser CSV/XLSX.

## 6. Flujo de navegación

- `Splash` (animación de inicio en `MainActivity`, ~2 s) → `Login` → `Dashboard`.
- Pestañas Admin: `Dashboard` · `Inventory` · `NewSale` · `Reports` · `Settings`.
- Pestañas Empleado: `Dashboard` · `Inventory` · `NewSale` · `Verifier`.
- Secundarias: `ScanEntry`, `ImportExcel` (solo admin).
- `MsNavHost` observa `SessionViewModel.currentUser`; si es `null` redirige a `Login` limpiando la pila. Rutas admin intentadas por un empleado redirigen a `Dashboard`.
- Al restaurar un respaldo, `SettingsViewModel` llama a `SessionManager.logout(aviso)`; el aviso se muestra en Login.

## 7. Diseño visual

- Tema oscuro por defecto: negro `#0B0B0C`, dorado `#D4A63A` / `#F0D58A`, crema para texto, contenedores dorados oscuros; estados de éxito/error propios.
- Animación de inicio: `ui/splash/SplashScreen.kt` (fondo negro, anillo dorado girando, monograma MS y textos), mostrada una vez por apertura con `rememberSaveable`.
- Logo y mockups actuales son marcadores de posición en `res/drawable/`; se reemplazan por los definitivos con el mismo nombre.
- Componentes reutilizables en `ui/components/`: `MsCard`, `MsPrimaryButton`, `MsSecondaryButton`, `SectionLabel`, `KpiCard`, `FeedbackBanner`, `EmptyState`, `MsChoiceChip`, `CodeInputField`, `ScannerPanel`, `MsConfirmDialog`.
- `CodeInputField` captura el `Enter` del lector Bluetooth HID en `onPreviewKeyEvent` y el `Done` del teclado suave; por defecto no abre el teclado automáticamente.

## 8. Respaldo y recuperación

- `BackupCodec`: sobre `app="ms-saldos-liquidaciones"`, `schemaVersion=1`; rechaza app distinta, versión incompatible, JSON inválido, campos faltantes o valores enum desconocidos con `BackupFormatException`.
- `BackupRepositoryImpl.importBackup` / `restoreAutoBackup`: valida antes de escribir, exige al menos un administrador activo, borra e inserta en una transacción en orden compatible con las llaves foráneas; si falla, no cambia nada. Restaura `cashFundCents` si viene.
- Copia automática: `BackupWorker` periódico diario (24 h, flex 6 h), trabajo único `ms_respaldo_automatico` con política `KEEP`; escribe de forma segura (archivo temporal + rename) y registra en historial.
- La exportación usa `CreateDocument("application/json")`; la importación usa `OpenDocument` con tipos JSON/texto/`*/*`.

## 9. Fase 2 (pendiente)

- Copia automática en **Google Drive** (requiere OAuth y credenciales propias del cliente).
- Sincronización entre varios celulares/usuarios.
- Firma de release propia (requiere keystore del cliente) y, si corresponde, publicación en Google Play.

### Implementado en v1.1.0 (antes listado como mejoras)

- Ventas por transferencia (no suman a la caja de efectivo).
- Arqueo de caja con conteo real e historial.
- Exportar CSV de ventas y compartir resumen del día.
- Costo por prenda y ganancia estimada.
- Anulación de venta por el administrador con motivo y reposición de prendas.
- Filtros, orden y búsqueda en inventario, ventas y prendas vendidas.
- Historial de precios y costos.
- Etiquetas PDF con código de barras Code 128.
- Respaldo JSON con los datos nuevos y compatibilidad con respaldos viejos.
- Animación de inicio y login sin credenciales visibles.

## 10. Estado de entrega

- Código fuente completo en este repositorio (público en GitHub: `ms-saldos-liquidaciones`).
- Workflow `.github/workflows/build.yml`: pruebas + APK debug + Release con tag automático en cada push a `main`.
- Pruebas unitarias JVM en `app/src/test/`.
- APK publicado en la sección **Releases** del repositorio.
