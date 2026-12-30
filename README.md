# MS Saldos y Liquidaciones

App Android **100 % local y offline** para el control de inventario y las ventas en efectivo de una tienda de ropa de liquidación (dos orígenes: **MS Store** y **Redi Store**).

![Vista promocional de la interfaz de MS Saldos y Liquidaciones](docs/presentacion/mockup_angulos_app.png)

*(Imagen promocional de referencia: Inicio, Inventario, Nueva venta y Reportes. Los datos son de ejemplo.)*

- Cada prenda es **una unidad** con un **código de barras alfanumérico único** (longitud variable; para imprimir etiquetas se recomienda **Code 128**).
- Se registra la entrada por **cámara**, **lector Bluetooth**, **teclado manual** o **importación de Excel/CSV**.
- Las ventas se cobran **solo en efectivo**, con **fondo de caja para dar suelto**, cálculo automático del vuelto y **ajuste del precio final** por prenda (Administrador y Empleado; queda registrado quién lo cambió).
- Incluye **verificador de códigos**, **reportes** (stock, prendas vendidas, totales por día/semana/mes/histórico, por origen y estado de caja) y **respaldo local en JSON legible** (exportar/importar + copia automática diaria).
- **No** es un sistema de facturación ni tributario: no emite comprobantes electrónicos, no calcula impuestos y no se conecta con SUNAT ni con ningún servicio de internet.

> Moneda: **dólar estadounidense (USD, `$`)**. Todos los importes se guardan en **centavos** (`Long`) para evitar errores de redondeo.

El APK se compila y publica automáticamente en **[Releases](../../releases)** con GitHub Actions cada vez que se hace push a `main`.

---

## 1. Roles y permisos

| Acción | Administrador | Empleado |
|---|---|---|
| Iniciar sesión / cerrar sesión | Sí | Sí |
| Ver stock e inventario | Sí | Sí |
| Registrar entrada de prendas (cámara, lector, manual) | Sí | Sí |
| Vender, ajustar precio final y cobrar en efectivo | Sí | Sí |
| Verificador de códigos | Sí | Sí |
| Editar o eliminar prendas | Sí | **No** |
| Importar Excel/CSV | Sí | **No** |
| Reportes y estado de caja | Sí | **No** |
| Configuración, usuarios y respaldos | Sí | **No** |

**Pestañas inferiores**

- **Administrador:** Inicio · Inventario · Vender · Reportes · Ajustes
- **Empleado:** Inicio · Inventario · Vender · Verificador

Los permisos se validan **dos veces**: la interfaz oculta o redirige las pantallas no permitidas y los repositorios (`ProductRepository`, `AuthRepository`, `BackupRepository`) vuelven a comprobar el rol antes de modificar datos.

### Credenciales iniciales (solo para pruebas)

La base de datos se crea la primera vez con estos dos usuarios:

| Usuario | Contraseña | Rol |
|---|---|---|
| `admin` | `admin123` | Administrador |
| `empleado` | `empleado123` | Empleado |

> **Importante:** cambia ambas contraseñas desde **Ajustes → Usuarios → Cambiar contraseña** antes de usar la app en el local. Las contraseñas se guardan con **PBKDF2-HMAC-SHA256** (120 000 iteraciones, salt aleatorio de 16 bytes, clave de 256 bits); nunca en texto plano.

La sesión vive solo en memoria: al cerrar la app (o al restaurar un respaldo) hay que volver a iniciar sesión.

---

## 2. Flujo de uso

### 2.1 Inicio (Dashboard)

- **Ventas de hoy** (con desglose de **efectivo** y **transferencia**), **prendas disponibles en stock** y **efectivo esperado en caja hoy** (`fondo de caja + ventas en efectivo de hoy`; las transferencias no suman a la caja).
- Accesos rápidos: **Vender**, **Registrar entrada**, **Verificador**; para el administrador además **Importar Excel**, **Reportes** y **Configuración**.
- Al abrir la app se muestra una **animación de inicio** breve (anillo dorado, monograma MS) antes del login. El login ya **no muestra credenciales** ni usuarios de prueba.

### 2.2 Registrar entrada de una prenda

Disponible para Administrador y Empleado desde **Inventario → Escanear entrada** o desde el acceso rápido **Registrar entrada**.

1. Escanea el código con la **cámara** (CameraX + ML Kit, modelo incluido en el APK, funciona sin internet y lee todos los formatos de código de barras), con un **lector Bluetooth HID** (se comporta como teclado: escribe el código y envía `Enter`) o escríbelo manualmente.
2. La app avisa si el código **ya está registrado** (para no duplicar prendas).
3. Completa **descripción**, **precio base (USD)**, **costo de compra (opcional, sirve para calcular la ganancia)** y **origen** (`MS Store` o `Redi Store`).
4. Al guardar, la prenda queda **Disponible** en el inventario. El origen seleccionado se conserva para la siguiente prenda (útil al registrar varias prendas del mismo lote).

### 2.3 Vender (Nueva venta)

1. Escanea cada prenda con la cámara, el lector Bluetooth o el campo de código. Se rechazan códigos no registrados, prendas ya vendidas y prendas repetidas en la misma venta.
2. El **precio de la etiqueta es solo una referencia**. En cada prenda del carrito pulsa **Ingresar precio**, escribe el **precio real de venta** y guarda. Ejemplo: la etiqueta dice `$30.00` y el cliente pide rebaja: el vendedor escribe `28.00` y la prenda pasa a venderse a `$28.00` (el precio de la etiqueta en el inventario no cambia). Se guardan:
   - precio de etiqueta (referencia),
   - precio de venta ingresado,
   - quién lo ingresó (nombre y rol).
   
   Si vuelves a escribir el valor de la etiqueta, la prenda deja de figurar como rebajada. Lo pueden hacer Administrador y Empleado, en efectivo o transferencia.
3. Elige la **forma de pago**: **Efectivo** o **Transferencia**. **No se manejan vueltos**: se cobra exactamente el total del carrito (ya con las rebajas).
   - **Efectivo:** el total suma al efectivo esperado en caja. La app muestra un aviso con el monto exacto que se registrará.
   - **Transferencia:** se registra el mismo total y **no** suma al efectivo de caja. Confirma solo cuando verifiques que el dinero llegó a la cuenta.
4. **Confirmar venta**:
   - Se ejecuta en una **transacción Room**: se revalida que cada prenda siga disponible, se crea la venta y su detalle, y se marcan las prendas como **Vendidas** (se descuenta el stock).
   - Si una prenda ya fue vendida o ya no existe, la operación se cancela completa y se muestra el motivo; no se cobra nada.
   - Se registran total, forma de pago, vendedor, fecha, costo y detalle por prenda (con el precio de venta real).
   - Si ingresaste un precio distinto al de la etiqueta, queda registrado en el **historial de precios**.
   - Al terminar se muestra el resumen con la forma de pago y el monto cobrado, y el carrito queda vacío para la siguiente venta.

> Las ventas **no se borran**: el administrador puede **anularlas** desde Reportes (ver 2.5). Las anuladas se conservan en el historial, devuelven las prendas al inventario y dejan de sumar a totales, caja y ganancia.

### 2.4 Verificador de códigos

Escanea o escribe un código y obtén uno de tres resultados:

- **No registrado:** ese código no existe en el inventario.
- **Disponible:** descripción, origen, fecha de entrada y precio base.
- **Ya vendida:** descripción, origen, fecha de entrada, **precio final de venta**, **vendedor** y **fecha de venta** (y si hubo ajuste de precio, el precio base y quién lo ajustó).

### 2.5 Reportes (solo Administrador)

Se recalculan automáticamente cuando cambia cualquier dato:

- **Compartir resumen** (envía el resumen del día como texto por WhatsApp u otra app) y **Exportar CSV** (guarda el detalle de todas las ventas con el selector de archivos; incluye anuladas y su motivo).
- **Ventas por período** (suma de los precios de venta reales, con rebajas): **hoy**, **esta semana** (lunes a hoy), **este mes** (día 1 a hoy) e **histórico**; con cantidad de ventas, prendas y desglose de efectivo/transferencia.
- **Métodos de pago:** efectivo y transferencia, hoy e histórico.
- **Caja de hoy:** fondo de caja + ventas en efectivo de hoy = **efectivo esperado en caja**; muestra también las transferencias del día (no suman a la caja).
- **Arqueo de caja:** botón **Arquear caja (contar efectivo)**; se escribe el efectivo contado y una observación opcional, y la app indica si **cuadra**, hay **sobrante** o **faltante**. Cada arqueo queda en el **historial de arqueos** con fecha, quién contó, monto esperado, contado y nota. El efectivo esperado no cambia por arquear.
- **Ganancia estimada:** ganancia de hoy e histórica = precio final menos costo, solo para prendas con costo registrado; indica cuántas prendas vendidas tienen costo.
- **Stock por origen:** disponibles y vendidas por `MS Store` / `Redi Store`, y total registrado.
- **Ventas por origen:** total facturado y prendas vendidas por origen (histórico).
- **Ventas:** últimas 30 ventas con forma de pago, vendedor y botón **Anular** (solo administrador). Para anular se exige un **motivo**; la venta queda como **ANULADA** con quién y cuándo la anuló, las prendas vuelven a estar **Disponibles** y la venta deja de sumar a totales, caja y ganancia. El total de ventas anuladas se muestra aparte.
- **Prendas vendidas:** listado de las últimas 100 (más recientes primero) con precio final, base si fue ajustado, origen, fecha/hora, vendedor, forma de pago, costo y ganancia si tiene costo, y datos de la venta. Tiene **búsqueda** por código, descripción o vendedor. Los totales incluyen todas las ventas aunque la lista esté limitada a 100.

> En **Inventario** el administrador puede **editar** una prenda (descripción, precio base, origen y costo), **eliminar** prendas no vendidas, **ordenar** por recientes / precio mayor / precio menor / A-Z, **filtrar** por origen y estado, y ver el **historial de precios y costos** (quién cambió, cuándo, valor anterior → nuevo, y si fue edición, costo o ajuste en venta). También puede **Imprimir etiquetas PDF** de las prendas disponibles filtradas: PDF A4 con descripción, precio, código de barras **Code 128** y el código en texto, guardado mediante el selector de archivos.

### 2.6 Fondo de caja y control de efectivo

- El **fondo de caja** (`cashFundCents`) es el **suelto base** que siempre queda en caja para dar vuelto. Se configura en **Ajustes → Fondo de caja (suelto)** (por ejemplo `$50.00`).
- No se manejan vueltos: cada venta en efectivo entra a caja por su **precio de venta real** (ya con la rebaja hecha en el carrito).
- **Efectivo esperado en caja hoy = fondo de caja + suma de totales de las ventas en efectivo de hoy.** Las ventas por **transferencia** y las ventas **anuladas** no suman.
- Este valor se muestra en **Inicio** y en **Reportes → Caja de hoy**, donde también se registran los **arqueos de caja** (efectivo contado vs. esperado, con sobrante/faltante y observación).

### 2.7 Importar Excel/CSV (solo Administrador)

Desde **Inicio → Importar Excel** (o **Inventario** en el menú del administrador):

1. Descarga la plantilla o prepara un archivo con estas columnas en la **primera fila**:

   | Columna | Obligatoria | Descripción |
   |---|---|---|
   | `codigo` | Sí | Código alfanumérico único de la etiqueta |
   | `descripcion` | Sí | Nombre o detalle de la prenda |
   | `precio_base` | Sí | Precio base en USD (acepta `35.50`, `35,50`, `$35`) |
   | `origen` | No | `MS Store` o `Redi Store` (si falta o está vacío, se usa el **origen por defecto** elegido en la pantalla) |

   Ejemplo:

   ```csv
   codigo,descripcion,precio_base,origen
   MSA001,Casaca jean azul M,35.50,MS Store
   REDI-77,Polo negro L,20,Redi Store
   MSA002,Pantalón negro 32,29.90,
   ```

   Se aceptan encabezados con tildes, mayúsculas y algunos alias (`código`, `descripción`, `precio`, `precio_base_usd`, `origen`, etc.).

2. Elige el archivo con el selector de Android. Formatos admitidos:
   - **`.xlsx`** (Excel moderno).
   - **`.csv` / `.txt`** con separador coma, punto y coma o tabulador; acepta comillas, saltos de línea dentro de comillas, BOM UTF-8 y, si el texto no es UTF-8 válido, vuelve a Windows-1252 (Excel en español).
   - El formato antiguo **`.xls` no se admite**: hay que guardarlo como `.xlsx` o `.csv`.
3. Revisa la **vista previa**: filas nuevas, existentes disponibles, existentes vendidas, inválidas y totales. Se muestran hasta 300 filas en pantalla, pero se importan **todas**.
4. Decide si actualizar prendas existentes:
   - **Por defecto los códigos repetidos se omiten** (solo se insertan los nuevos).
   - Si activas **“Actualizar prendas existentes disponibles”**, se actualizan descripción, precio base y origen **solo de prendas que siguen Disponibles**. Las prendas **ya vendidas nunca se modifican**.
5. Las filas con errores (código vacío, descripción vacía, precio vacío/inválido/≤ 0, origen no reconocido, código repetido dentro del mismo archivo) **no se importan** y se listan con su número de fila y el motivo.
6. Al finalizar se muestra un resumen: insertadas, actualizadas, omitidas por existir, omitidas por vendidas e inválidas.

**Detalles técnicos de la importación**

- Tamaño máximo del archivo: **15 MB**. Se lee completo en memoria; si el archivo es enorme puede tardar.
- Para leer `.xlsx` se usa un **lector propio y liviano** (`XlsxTableReader`): descomprime el ZIP y lee `xl/sharedStrings.xml`, `xl/workbook.xml`, `xl/_rels/workbook.xml.rels` y la primera hoja de cálculo (`xl/worksheets/…`). Así se evita Apache POI (APK mucho más pequeño y sin conflictos en Android) y funciona sin internet.
- El orden de columnas no importa: se reconocen por el encabezado. Si un archivo tiene filas en blanco, se ignoran conservando el número de fila original para los errores.
- Si el archivo no tiene las columnas obligatorias, está vacío o dañado, se muestra el error y no se importa nada.

### 2.8 Configuración (solo Administrador)

- **Fondo de caja (suelto):** consultar y guardar el monto base en USD.
- **Usuarios:** listar, **crear** (nombre visible, usuario, rol y contraseña), **cambiar contraseña** y **activar/desactivar**. No se puede desactivar el propio usuario ni dejar la app sin al menos un administrador activo.
  - Usuario: 3 a 20 caracteres, minúsculas, números, punto, guion o guion bajo.
  - Contraseña: mínimo 6 caracteres.
- **Respaldo local:**
  - **Exportar respaldo (JSON):** usa el selector de archivos de Android (SAF) para elegir dónde guardar (por ejemplo, `Descargas`). Nombre sugerido: `ms_saldos_respaldo_AAAAMMDD_HHMM.json`.
  - **Importar respaldo desde archivo:** elige un JSON exportado por la app. Se valida antes de tocar la base de datos y luego se reemplazan **todas** las prendas, ventas y usuarios en una transacción. Si el archivo no es válido o no contiene un administrador activo, no se cambia nada. Al terminar se cierra la sesión para que ingreses con un usuario del respaldo.
  - **Copia automática diaria:** `WorkManager` ejecuta un respaldo diario en la carpeta interna de la app (`files/respaldos/auto_ultimo.json`), aunque no haya internet. En **Ajustes** se ve si existe y cuándo fue la última; se puede **crear una copia ahora** y **restaurar la última copia automática** (también cierra la sesión).
  - **Historial:** últimos 10 movimientos de respaldo (exportado/importado, archivo, tamaño, fecha y usuario).
- **Acerca de:** versión de la app y moneda.

**Contenido del respaldo JSON**

```json
{
  "app": "ms-saldos-liquidaciones",
  "schemaVersion": 1,
  "exportedAtMillis": 1767225600000,
  "cashFundCents": 5000,
  "users": [
    {
      "id": 1,
      "username": "admin",
      "displayName": "Administrador",
      "role": "ADMIN",
      "passwordHash": "…",
      "salt": "…",
      "isActive": true,
      "createdAt": 1767225600000
    }
  ],
  "products": [ "…" ],
  "sales": [ "…" ],
  "saleItems": [ "…" ]
}
```

- Es un archivo **JSON legible** (indentado) que puedes copiar a una PC o a la nube.
- Incluye usuarios con sus **hashes PBKDF2 y salt** (nunca contraseñas en texto plano), prendas, ventas, detalle de ventas y fondo de caja.
- **Advertencia:** el respaldo permite restaurar la app, pero los hashes de contraseñas quedan en el archivo. Guárdalo en un lugar seguro.

---

## 3. Arquitectura y stack

| Componente | Tecnología |
|---|---|
| Lenguaje | Kotlin 2.0.21 (JDK 17) |
| UI | Jetpack Compose + Material 3 (tema oscuro negro/dorado/crema) |
| Navegación | Navigation Compose 2.8.5 |
| Persistencia local | Room 2.6.1 (SQLite), sin servidor |
| Inyección de dependencias | Hilt 2.52 + Hilt Work 1.2.0 |
| Preferencias | DataStore Preferences 1.1.1 |
| Respaldo automático | WorkManager 2.10.0 |
| Cámara / códigos | CameraX 1.4.1 + ML Kit Barcode Scanning 17.3.0 (modelo incluido) |
| Red | Ninguna. Se elimina el permiso `INTERNET` que ML Kit declara para telemetría: la app no puede salir a internet |
| Excel/CSV | Lector propio (`ZipInputStream` + DOM para `.xlsx`; parser CSV propio) |
| Android | minSdk 26 (Android 8.0), target/compileSdk 35, `applicationId com.mssaldos.liquidaciones` |
| Build | AGP 8.7.3, Gradle 8.9, KSP 2.0.21-1.0.28 |

### Estructura del proyecto

```text
ms-saldos-liquidaciones/
├─ .github/workflows/build.yml        # CI: pruebas + APK + Release con tag automático
├─ app/src/main/java/com/mssaldos/liquidaciones/
│  ├─ data/
│  │  ├─ local/                       # Room: entidades, DAOs, MsDatabase, seed
│  │  ├─ repository/                  # Implementaciones de los repositorios
│  │  ├─ backup/                      # BackupCodec (JSON legible)
│  │  ├─ excel/                       # InventoryImportParser, CsvTableReader, XlsxTableReader
│  │  ├─ security/                    # PasswordHasher (PBKDF2)
│  │  └─ work/                        # BackupWorker (copia diaria)
│  ├─ domain/
│  │  ├─ model/                       # Modelos puros (Product, Sale, Money, …)
│  │  ├─ repository/                  # Contratos de repositorio
│  │  ├─ session/                     # SessionManager (sesión en memoria)
│  │  └─ usecase/                     # Lógica de negocio pura y testeable
│  ├─ ui/
│  │  ├─ auth, dashboard, inventory, entry, sale, verifier,
│  │  │  imports, reports, settings  # Pantallas + ViewModels
│  │  ├─ splash/                      # Animación de inicio (anillo dorado + monograma MS)
│  │  ├─ labels/                      # LabelPdf: etiquetas PDF con código de barras Code 128
│  │  ├─ components/                  # Componentes reutilizables (CodeInputField, ScannerPanel, …)
│  │  ├─ navigation/                  # Rutas, scaffolds y NavHost
│  │  ├─ session/                     # SessionViewModel
│  │  ├─ theme/                       # Colores, tipografía, formas
│  │  └─ util/                        # Formato de fechas y tamaños
│  ├─ di/                             # Módulos Hilt
│  ├─ MainActivity.kt
│  └─ MsApplication.kt                # Configuration.Provider de WorkManager
├─ app/src/test/…                     # Pruebas unitarias JVM
├─ app/src/main/res/drawable/         # logo_ms.png y mockups (reemplazables)
├─ docs/CONTEXTO.md                   # Notas de contexto y decisiones
└─ README.md
```

### Decisiones de diseño

- **Clean-ish architecture:** `ui` (Compose + ViewModel) → `domain` (modelos, casos de uso, contratos) → `data` (Room, DataStore, SAF, WorkManager). La lógica sensible (verificación, venta, stock, reportes, importación, formato de dinero) está en objetos/casos de uso puros que se prueban con JUnit sin Android.
- **Dinero en centavos:** `Money.parseToCents` acepta `35`, `35.50`, `35,50`, `$ 35.00`, `US$ 35`, `S/ 35`, `1,234.50` y `1.234,50`; `Money.format` muestra `$1,234.50`; `Money.formatPlain` muestra `1234.50` (para editar).
- **Venta atómica:** `SaleRepositoryImpl.confirmSale` corre dentro de `db.withTransaction`. Las reglas de stock están en `SaleStockPolicy` (puro): `validateAvailability` y `applySale`.
- **Fechas:** los reportes usan la zona horaria local del celular (`Clock` / `ZoneId.systemDefault()`); la semana empieza el **lunes** y el mes el **día 1**.
- **Códigos:** se normalizan con `trim()`; se guardan como texto y son únicos por índice en Room. La cámara lee todos los formatos; la app genera etiquetas imprimibles con **Code 128** (juego B, `Code128.kt` + `LabelPdf.kt`), que admite códigos alfanuméricos de longitud variable.
- **Pagos y anulaciones:** `PaymentMethod { CASH, TRANSFER }` y `SaleStatus { COMPLETED, VOIDED }`. No hay vueltos: en efectivo se cobra el total exacto del carrito (los campos heredados `cashReceivedCents`/`changeCents` guardan el total y 0) y en transferencia ambos quedan en 0; las transferencias no suman a la caja. El precio de etiqueta es referencia: el vendedor ingresa el precio real de venta por prenda y la diferencia queda en `price_history` y en `sale_items`. Anular es exclusivo del administrador, exige motivo y devuelve las prendas a **Disponible** dentro de la misma transacción; la venta no se borra.
- **Base de datos Room v2:** migración explícita `MIGRATION_1_2` (sin borrado destructivo) que agrega forma de pago, estado/anulación y costos, y crea `cash_counts` (arqueos) y `price_history` (historial de precios y costos). El respaldo JSON mantiene `schemaVersion = 1` y es compatible con respaldos viejos (los campos nuevos toman valores por defecto: efectivo, completada, costo 0, sin arqueos ni historial).
- **Ganancia:** solo se calcula con prendas que tienen `costCents > 0`; el costo se guarda como foto en cada ítem de venta al momento de vender.
- **Archivos exportados:** CSV de ventas y PDF de etiquetas se guardan con el selector de Android (SAF, `CreateDocument`), sin permisos de almacenamiento. El resumen del día se comparte como texto con `Intent.ACTION_SEND`.
- **Escaneo:** `CodeInputField` combina cámara (`ScannerPanel`), lector Bluetooth HID (eventos de teclado `Enter`/`NumPadEnter`) y teclado en pantalla; `ScannerPanel` aplica un antirrebote de 2,2 s por código para no agregar dos veces la misma prenda.

---

## 4. Compilar e instalar localmente

### Requisitos

- **JDK 17** (por ejemplo, Eclipse Temurin 17).
- **Android SDK** con `platforms;android-35`, `build-tools;35.0.0` y `platform-tools` (Android Studio Ladybug o superior los instala; también sirven las command-line tools).
- Conexión a internet **solo para la primera compilación** (Gradle descarga dependencias). La app instalada funciona sin internet.
- No hace falta configurar nada más: el proyecto incluye el **Gradle Wrapper** (`gradlew` / `gradlew.bat`).

### Configurar el SDK

Crea `local.properties` en la raíz del proyecto (no se sube a Git; ya está en `.gitignore`):

```properties
# Windows (escapa la barra y los dos puntos)
sdk.dir=C\:\\Users\\TU_USUARIO\\AppData\\Local\\Android\\Sdk
```

```properties
# macOS / Linux
sdk.dir=/home/TU_USUARIO/Android/Sdk
```

También puedes usar la variable de entorno `ANDROID_HOME` en lugar de `local.properties`.

### Comandos

```bash
# Linux / macOS
export JAVA_HOME=/ruta/al/jdk-17
./gradlew testDebugUnitTest          # pruebas unitarias
./gradlew assembleDebug              # APK debug
./gradlew assembleRelease            # APK release sin firmar (requiere firma propia para distribuir)
```

```powershell
# Windows PowerShell
$env:JAVA_HOME = "C:\ruta\al\jdk-17"
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

El APK debug queda en:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Para instalarlo en un celular conectado por USB con depuración USB activada:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

O copia el APK al celular, actívalo como origen desconocido y ábrelo.

> **Firma:** el APK publicado en Releases es **debug** (firmado con la clave de depuración de Android). Sirve para instalar y probar en el local. Para Google Play o distribución formal se debe generar un keystore propio y firmar la variante `release`; no subas el keystore ni sus contraseñas al repositorio.

---

## 5. Publicación automática con GitHub Actions

El workflow [`.github/workflows/build.yml`](.github/workflows/build.yml) se ejecuta:

- en cada **push a `main`**,
- en **pull requests** hacia `main` (solo compila y prueba, sin publicar),
- manualmente con **workflow_dispatch**.

Pasos que realiza:

1. Configura **JDK 17 (Temurin)** y Gradle con caché.
2. Ejecuta `./gradlew --no-daemon testDebugUnitTest assembleDebug`.
3. Renombra el APK a `ms-saldos-liquidaciones-v1.0.<número_de_ejecución>.apk` y lo sube como **artefacto** del workflow.
4. Si es un push a `main`, crea el **tag automático** `v1.1.<número_de_ejecución>` y publica un **GitHub Release** con el APK adjunto, notas generadas automáticamente e instrucciones de instalación.

Para descargar el APK: pestaña **Releases** del repositorio → elige la última versión → sección **Assets** → `ms-saldos-liquidaciones-v….apk`.

Para publicar una versión nueva basta con hacer push (o merge) a `main`; el número de versión se incrementa solo.

---

## 6. Pruebas

Las pruebas unitarias JVM (JUnit 4 + `kotlinx-coroutines-test` + `org.json`) cubren la lógica crítica:

| Archivo | Qué verifica |
|---|---|
| `domain/model/MoneyTest.kt` | Formato `$`, formato plano, parseo de montos y rechazo de valores inválidos. |
| `data/security/PasswordHasherTest.kt` | PBKDF2: mismo hash con el mismo salt, verificación correcta/incorrecta, salts distintos y hash sin contraseña en claro. |
| `domain/usecase/inventory/RegisterProductUseCaseTest.kt` | Registro de prenda: código/descripción obligatorios, precio mayor a 0, `trim`, estado Disponible y código duplicado. |
| `domain/usecase/settings/UpdateCashFundUseCaseTest.kt` | Fondo de caja: rechaza negativo, permite 0 y guarda montos positivos. |
| `domain/usecase/inventory/VerifyCodeUseCaseTest.kt` | Verificador: no registrado, disponible con datos/precio, vendida con datos de venta; también sin detalle de venta. |
| `domain/usecase/sales/SaleMathTest.kt` | Totales del carrito con precios finales, vuelto, monto faltante y efectivo esperado en caja. |
| `domain/usecase/sales/ConfirmSaleUseCaseTest.kt` | Validaciones previas (carrito vacío, precio negativo, prenda repetida, efectivo insuficiente), venta por transferencia (no exige efectivo y pasa 0) y efectivo por defecto. |
| `domain/usecase/sales/SaleStockPolicyTest.kt` | **Descuento de stock:** revalidación de disponibilidad y paso de Disponible a Vendida con `soldAt`/`saleId`; inmutabilidad. |
| `domain/usecase/inventory/ImportUseCasesTest.kt` | Vista previa de importación (nuevas, existentes disponibles/vendidas, errores, duplicados) e importación (solo actualiza disponibles, nunca vendidas). |
| `domain/usecase/reports/ReportCalculatorTest.kt` | Stock, totales por día/semana/mes/histórico, ventas por origen, caja (fondo + ventas en efectivo de hoy), transferencias que no suman a caja, anuladas excluidas y ganancia solo con costo registrado. |
| `data/backup/BackupCodecTest.kt` | Respaldo JSON: ida y vuelta, formato legible, rechazo de archivos ajenos/corruptos/versión incorrecta y compatibilidad con respaldos viejos sin los campos nuevos. |
| `data/excel/CsvTableReaderTest.kt` | Separadores `,` `;` tabulador, comillas, saltos de línea, BOM, Windows-1252. |
| `data/excel/ImportParserTest.kt` | Encabezados con tildes/alias, `.csv`, `.xlsx` real construido en memoria (sharedStrings, inlineStr, celdas dispersas), archivos vacíos/corruptos. |

```bash
./gradlew testDebugUnitTest
```

El reporte HTML queda en `app/build/reports/tests/testDebugUnitTest/index.html`.

> La prueba de la transacción Room real (integración con SQLite) no se ejecuta en CI porque requiere emulador; la regla de descuento de stock sí está cubierta de forma pura en `SaleStockPolicyTest` y la transacción está respaldada por `db.withTransaction`.

---

## 7. Imágenes y marca

El tema visual usa **negro** (`#0B0B0C`), **dorado** (`#D4A63A` / `#F0D58A`) y **crema** para textos y superficies. Los archivos de imagen actuales son **marcadores de posición** generados para el proyecto:

| Archivo | Uso |
|---|---|
| `app/src/main/res/drawable/logo_ms.png` | Logo en Inicio de sesión, Dashboard y Configuración |
| `app/src/main/res/drawable/mockup_dashboard.png` | Referencia visual del dashboard |
| `app/src/main/res/drawable/mockup_inventario.png` | Referencia visual del inventario |
| `app/src/main/res/drawable/mockup_reportes.png` | Referencia visual de reportes |
| `app/src/main/res/drawable/mockup_contabilidad.png` | Referencia visual de caja/contabilidad |

Para reemplazarlos por los definitivos, sustituye los archivos **con el mismo nombre** (PNG; por ejemplo logo cuadrado de 512×512 px) y vuelve a compilar. No hace falta cambiar código. Los íconos de la app (`mipmap-anydpi-v26/ic_launcher*.xml` y `drawable/ic_launcher_*.xml`) usan el esquema adaptativo de Android con los colores de marca.

---

## 8. Limitaciones conocidas y Fase 2

- **Un solo celular / un solo usuario a la vez:** los datos viven en la base Room del dispositivo; no hay sincronización entre equipos.
- **Sin Google Drive todavía:** el respaldo automático es local (carpeta interna de la app) y el respaldo manual se exporta con el selector de Android. La copia automática a Google Drive está planificada para la **Fase 2**.
- **Pagos:** solo **efectivo** y **transferencia** (se registra como forma de pago, sin conciliación bancaria); no hay tarjeta, pagos mixtos ni créditos. **No se calcula vuelto**: se cobra el total con la rebaja ya aplicada.
- **Sin facturación ni impuestos:** no emite comprobantes tributarios; es control interno de inventario y caja.
- **Anulaciones:** una venta anulada se conserva como historial (no se borra) y devuelve las prendas como disponibles; si una prenda ya se revendió después, no se toca. No hay devolución parcial por ítem.
- **Firma del APK:** el APK publicado es **debug**; la firma propia de release (keystore) queda para cuando el cliente entregue su clave.
- **Animación de inicio:** dura ~2 segundos; se muestra una vez por apertura de la app.
- **Importación `.xlsx` básica:** lee la **primera hoja** del libro; no interpreta fórmulas (usa el último valor guardado por Excel), fechas, celdas combinadas ni imágenes. Si una celda de precio viene como fórmula sin valor guardado, se marca como precio vacío. Para archivos muy grandes (cerca de 15 MB) la lectura puede tardar unos segundos.
- **Cámara:** el escaneo requiere permiso de cámara y buena iluminación; si el celular no tiene cámara, siempre se puede usar el lector Bluetooth o el ingreso manual.
- **Lector Bluetooth:** debe estar configurado en modo **HID / teclado** y terminar cada lectura con `Enter`. La app no usa Bluetooth clásico ni BLE propietario.
- **Sesión:** al cerrar la app se pierde la sesión (no hay “recordar sesión”); es intencional por seguridad en un celular compartido.
- **Respaldo y contraseñas:** el respaldo contiene hashes PBKDF2; si un archivo de respaldo se filtra, conviene cambiar las contraseñas después de restaurarlo.

---

## 9. Solución de problemas

- **“No se pudo leer el archivo” al importar:** confirma que sea `.xlsx` o `.csv` (no `.xls`), que la primera fila tenga `codigo`, `descripcion` y `precio_base`, y que el archivo no supere 15 MB.
- **Los acentos se ven raros en un CSV:** guarda el CSV como **UTF-8** desde Excel (“CSV UTF-8 delimitado por comas”); si no, la app intentará Windows-1252 automáticamente.
- **El lector Bluetooth no agrega la prenda:** haz clic en el campo **Código** antes de escanear, verifica que el lector esté en modo HID y que envíe `Enter` al final; también puedes escribir el código y pulsar **Agregar**.
- **La cámara no enfoca:** limpia el lente, acerca la etiqueta a unos 10–15 cm, evita reflejos y usa el campo manual si persiste.
- **“No se pudo confirmar la venta” / prenda ya vendida:** otra venta ya usó esa prenda o fue eliminada; quítala del carrito y vuelve a intentar.
- **No aparece el APK en Releases:** revisa la pestaña **Actions**; si el workflow falló, el log muestra el paso exacto. En pull requests no se publica Release por diseño.

---

## 10. Documentación adicional

- [`docs/CONTEXTO.md`](docs/CONTEXTO.md): resumen de decisiones de producto, modelo de datos y alcance de la Fase 2.

---

Hecho para **MS Saldos y Liquidaciones**. Uso interno del local; moneda USD.
