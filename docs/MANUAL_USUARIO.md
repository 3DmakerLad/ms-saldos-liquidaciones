# MS Saldos y Liquidaciones — Manual de Usuario Completo

## 📱 Versión: v1.1.0 | 🌐 Idioma: Español | 📅 Actualizado: 30/12/2026

<img src="https://raw.githubusercontent.com/darlock777/ms-saldos-liquidaciones/main/docs/presentacion/mockup_angulos_app.png" alt="Vista promocional de MS Saldos y Liquidaciones - 4 celulares en ángulos mostrando Inicio, Inventario, Nueva venta y Reportes" width="100%" style="margin:12px 0;border-radius:8px">

*(Vista de referencia: 4 pantallas principales en perspectiva 3D. De izquierda a derecha y arriba abajo: Inicio, Inventario, Nueva venta, Reportes. Los datos son de ejemplo.)*

---

## 🔐 1. Inicio de Sesión

La app siempre arranca con una **animación de inicio** breve (~2 segundos: anillo dorado girando y monograma MS) y luego muestra la pantalla de **Login**. No hay acceso sin iniciar sesión. El login **no muestra** usuarios, contraseñas ni credenciales de prueba.

### Credenciales iniciales (solo para el administrador)

| Usuario | Contraseña | Rol | Qué puede hacer |
|---|---|---|---|
| `admin` | `admin123` | Administrador | **Todo**: inventario, ventas, precios, reportes, usuarios, respaldos, configuración. |
| `empleado` | `empleado123` | Empleado | **Registrar entrada**, **vender**, **ajustar precio**, **verificador**; **no**: editar/eliminar prendas, importar Excel, reportes, configuración. |

### Después de iniciar sesión
- La sesión vive **solo en memoria**: al cerrar la app (o restaurar un respaldo) hay que volver a ingresar usuario y contraseña.
- Si el usuario es **Empleado**, las pantallas/admin no visibles están ocultas o redirigidas al Dashboard.
- **Cambia las contraseñas** inmediatamente desde **Ajustes → Usuarios → Cambiar contraseña**. Usa entre 6 y 20 caracteres, minúsculas, números, punto, guion o guion bajo.

---

## 👤 2. Roles y Permisos

### 2.1 Administrador

| Función | Pantalla / Menú | Acceso |
|---|---|---|
| Iniciar / cerrar sesión | Login / Dashboard | ✅ |
| Ver stock e inventario | Dashboard · Inventario | ✅ |
| Registrar entrada de prendas | Inventario → Escanear entrada | ✅ |
| Vender, ajustar precio final y cobrar | Nueva venta | ✅ |
| Verificador de códigos | Verificador | ✅ |
| **Editar o eliminar prendas** | Inventario → prenda · menú | ✅ |
| **Importar Excel / CSV** | Dashboard → Accesos rápidos · Inventario | ✅ |
| **Reportes y estado de caja** | Dashboard · Reportes | ✅ |
| **Configuración, usuarios y respaldos** | Ajustes | ✅ |
| Configurar fondo de caja | Ajustes → Fondo de caja | ✅ |
| Crear / cambiar usuarios | Ajustes → Usuarios | ✅ |
| Exportar / importar respaldo JSON | Ajustes → Respaldo | ✅ |
| Ver historial de respaldos | Ajustes → Historial | ✅ |

### 2.2 Empleado

| Función | Pantalla / Menú | Acceso |
|---|---|---|
| Iniciar / cerrar sesión | Login / Dashboard | ✅ |
| Ver stock e inventario | Dashboard · Inventario | ✅ |
| Registrar entrada de prendas (cámara, lector, manual) | Inventario → Escanear entrada | ✅ |
| **Vender, ajustar precio final y cobrar** | Nueva venta | ✅ |
| **Verificador de códigos** | Verificador | ✅ |
| Editar o eliminar prendas | **No disponible** (oculto) | ❌ |
| **Importar Excel / CSV** | **No disponible** (oculto) | ❌ |
| **Reportes y estado de caja** | **No disponible** (oculto) | ❌ |
| **Configuración, usuarios y respaldos** | **No disponible** (oculto) | ❌ |
| Cambiar propio fondo de caja | **No disponible** | ❌ |

**Cómo se validan los permisos:**
1. **Interfaz:** La app oculta o redirige los ítems que el rol no puede usar (Bottom nav, botones, menús).
2. **Repositorio:** Cada operación en la base de datos (`ProductRepository`, `AuthRepository`, `BackupRepository`) vuelve a verificar el rol antes de modificar datos. Intentos no autorizados fallan silenciosamente o muestran aviso.

---

## ⏏️ 3. Flujo de Uso — Administrador

### 3.1 Dashboard (Inicio)
Al entrar, ves el resumen de hoy:

- **Ventas de hoy:** monto total de las ventas completadas de hoy (efectivo + transferencia), con desglose de **efectivo** y **transferencia**.
- **Stock disponible:** número de prendas con status `Disponible`.
- **Vendidas (histórico):** total de prendas vendidas (desde que se usa la app).
- **Caja de hoy:** **Fondo de caja + Ventas en efectivo de hoy** = efectivo esperado en caja al cerrar. Las **transferencias** se muestran como aviso y **no suman** a la caja.
- **Accesos rápidos:** Vender · Registrar entrada · Verificador (para admin también: Importar Excel · Reportes · Configuración).

**KPIs en la tarjeta "Caja de hoy":**
```
Fondo de caja $100.00  +  Ventas en efectivo de hoy $248.50  =  Efectivo esperado $348.50
Transferencias de hoy: $120.00 (no entran a la caja de efectivo)
```
*Incluye el efectivo que siempre se deja en caja para dar suelto.*

### 3.2 Inventario
Ver y gestionar las prendas registradas.

- **Buscar:** escribir código o descripción.
- **Filtros:** Todos los orígenes / MS Store / Redi Store y estado (Todas / Disponibles / Vendidas).
- **Ordenar:** Recientes · Precio mayor · Precio menor · A - Z.
- **Lista de prendas:** cada una muestra código, descripción, precio, origen y status. Si tiene costo registrado, muestra **Costo** y **Ganancia estimada**.
- **Acciones:**
  - *Escanear entrada:* abrir cámara o usar lector Bluetooth para registrar una prenda nueva (incluye **costo de compra opcional**).
  - *Importar Excel:* cargar un archivo con varias prendas a la vez (ver sección 3.7).
  - *Imprimir etiquetas PDF:* genera un PDF A4 con las prendas **disponibles** que coinciden con los filtros actuales; cada etiqueta trae descripción, precio, **código de barras Code 128** y el código en texto. Se guarda con el selector de archivos de Android.
  - *Ver historial de precios:* lista los cambios de **precio base** y **costo** (quién, cuándo, valor anterior → nuevo, y si fue edición, costo o ajuste al vender).
  - *Editar (solo Admin):* cambiar descripción, precio base, origen y costo.
  - *Eliminar (solo Admin):* borrar prenda (solo si status = `AVAILABLE`, nunca vendida).

### 3.3 Nueva venta (Vender)

1. **Escaneador activo:** la app usa la cámara (CameraX + ML Kit), lector Bluetooth HID (como teclado) o campo de código manual.
2. **Añadir prendas al carrito:**
   - Escanea cada prenda; se rechazan códigos no registrados, ya vendidas o repetidas en la misma venta.
   - Se muestra en el carrito: descripción, código, **precio final** (puede ser el precio base o ajustado).
3. **Ingresar el precio de venta (opcional, ambos roles):**
   - El **precio de la etiqueta es solo una referencia**. En el carrito, cada prenda muestra "Etiqueta (referencia)" y "Precio de venta".
   - Si el cliente pide rebaja (ej.: etiqueta `$30.00` y se vende en `$28.00`), pulsa **Ingresar precio**, escribe `28.00` y guarda.
   - La prenda queda en `$28.00` con el aviso "Se vende a $28.00 (etiqueta $30.00). Precio ingresado por <vendedor>". El precio de la etiqueta en el inventario **no cambia**.
   - Se guardan: precio de etiqueta, precio de venta y **quién lo ingresó** (nombre + rol). Si vuelves a escribir el valor de la etiqueta, la prenda deja de figurar como rebajada.
4. **Forma de pago:** elige **Efectivo** o **Transferencia**. La rebaja funciona **igual** en las dos.
   - **No se manejan vueltos**: en ambas formas de pago se cobra exactamente el **Total a pagar** del carrito (ya con las rebajas).
   - **Efectivo:** el total suma al efectivo esperado en caja; la app muestra un aviso verde con el monto exacto que se registrará.
   - **Transferencia:** se registra el mismo total, pero **no suma a la caja**; aparece un aviso dorado. Confirma solo cuando verifiques que el dinero llegó a la cuenta.
5. **Confirmar venta:**
   - Se ejecuta en una **transacción Room**: se revalida que cada prenda siga `Disponible`, se crea la venta y sus detalles, y se marcan como `Vendidas` (stock descontado).
   - Si alguna prenda ya no está disponible, la operación se **cancela completa** y se muestra el motivo; **no se cobra nada**.
   - Se guarda también el **costo** de cada prenda al momento de vender (para la ganancia) y los precios de venta ingresados en el historial.
   - Al terminar: se muestra resumen con forma de pago y monto cobrado; el carrito queda vacío y la forma de pago vuelve a **Efectivo** para la siguiente venta.

> **Efectivo y transferencia** son las dos formas de pago. Solo las ventas en efectivo suman al efectivo esperado en caja; las transferencias se ven en Inicio y Reportes como monto cobrado por transferencia. El costo es opcional: si una prenda no tiene costo, no se incluye en la ganancia.

### 3.4 Verificador de códigos
- Escanea o escribe un código.
- Obtén uno de tres resultados:
  1. **No registrado:** "Este código no está registrado en el inventario".
  2. **Disponible:** descripción, origen, fecha de entrada y **precio base**.
  3. **Ya vendida:** descripción, origen, fecha de entrada, **precio final de venta**, **vendedor** y **fecha de venta**; si hubo ajuste de precio, muestra precio base y quién lo ajustó.
- Sirve para consultar cualquier prenda sin necesidad de entrar al inventario.

### 3.5 Reportes (solo Administrador)
- **Compartir resumen:** envía el resumen del día como texto (WhatsApp u otra app).
- **Exportar CSV:** guarda el detalle de **todas** las ventas (incluidas las anuladas, con su motivo) compatible con Excel.
- **Ventas por período:** hoy, esta semana (lunes a hoy), este mes (día 1 a hoy), histórico. Con cantidad de ventas, prendas y desglose de **efectivo / transferencia**.
- **Métodos de pago:** efectivo y transferencia, hoy e histórico.
- **Caja de hoy:** fondo de caja + ventas en efectivo de hoy = efectivo esperado. Muestra también las transferencias de hoy (no van a caja).
- **Arquear caja (contar efectivo):** escribe el efectivo contado y una observación opcional; la app indica **cuadra exacto**, **sobrante** o **faltante**. Queda en el **Historial de arqueos** con fecha, quién contó, esperado, contado y nota. Arquear no modifica el efectivo esperado.
- **Ganancia estimada:** ganancia de hoy e histórica = precio de venta (con la rebaja) − costo, solo en prendas con costo registrado; muestra cuántas prendas vendidas tienen costo.
- **Stock por origen:** disponibles y vendidas por MS Store y Redi Store, y total.
- **Ventas por origen (histórico):** total facturado y prendas vendidas por cada origen.
- **Ventas (anular):** últimas 30 ventas con forma de pago, vendedor y botón **Anular**. Solo el administrador puede anular; se exige un **motivo**. La venta queda como **ANULADA** (con quién y cuándo), las prendas vuelven a estar **Disponibles** y la venta deja de sumar a totales, caja y ganancia. Las anuladas no se borran.
- **Prendas vendidas:** listado de las últimas ventas (máx. 100, más recientes primero) con precio final, base si fue ajustado, origen, fecha/hora, vendedor, forma de pago, costo y ganancia (si tiene costo). Incluye **búsqueda** por código, descripción o vendedor. Los totales incluyen **todas** las ventas aunque la lista esté limitada a 100.

### 3.6 Ajustes (solo Administrador)
- **Fondo de caja (suelto):** consultar y guardar el monto base en USD. Siempre queda en caja para dar vuelto.
- **Usuarios:**
  - Listar usuarios existentes.
  - **Crear usuario:** nombre visible, usuario (3–20 chars, minúsculas, números, punto, guion, guion bajo), rol (Admin/Empleado) y contraseña (mín. 6 chars).
  - **Cambiar contraseña:** usuario actualiza su propia clave (PBKDF2-HMAC-SHA256, 120k iteraciones).
  - **Activar/desactivar:** no se puede desactivar al propio usuario ni dejar la app sin al menos un admin activo.
- **Respaldo local:**
  - **Exportar respaldo (JSON):** selector de archivos Android (SAF). Nombre sugerido: `ms_saldos_respaldo_AAAAMMDD_HHMM.json`. Incluye usuarios (hashes), prendas (con costo), ventas (forma de pago, estado/anulación), detalle, fondo de caja, arqueos e historial de precios.
  - **Importar respaldo:** elegir un JSON exportado. Valida y reemplaza **todo** (prendas, ventas, usuarios, arqueos e historial) en transacción. Acepta también respaldos de la versión 1.0.x (sin los campos nuevos: se toman como efectivo, completadas y costo 0). Si no tiene admin activo, no cambia nada. Al terminar, cierra sesión para ingresar con usuario del respaldo.
  - **Copia automática diaria:** WorkManager crea un respaldo cada 24 h en `files/respaldos/auto_ultimo.json`. En Ajustes se ve cuándo fue la última y se puede restaurar (cierra sesión).
  - **Historial:** últimos 10 movimientos (exportado/importado, archivo, tamaño, fecha, usuario).
- **Acerca de:** versión de la app y moneda.

### 3.7 Importar Excel / CSV (solo Administrador)
Desde **Inicio → Importar Excel** o **Inventario** en el menú del admin:

1. **Preparar el archivo:** primera fila con columnas obligatorias:
   ```
   codigo, descripcion, precio_base, [origen]
   ```
   - `codigo`: alfanumérico único (Code 128 recomendado).
   - `descripcion`: nombre o detalle de la prenda.
   - `precio_base`: en USD, acepta `35.50`, `35,50`, `$35`.
   - `origen`: `MS Store` o `Redi Store` (opcional; si falta, usa el origen por defecto).

   Ejemplo CSV:
   ```csv
   codigo,descripcion,precio_base,origen
   MSA001,Casaca jean azul M,35.50,MS Store
   REDI-77,Polo negro L,20,Redi Store
   MSA002,Pantalón negro 32,29.90,
   ```

2. **Elegir el archivo:** selector de Android (acepta `.xlsx` y `.csv`/`.txt`).

3. **Vista previa:** se muestran filas nuevas, existentes disponibles, existentes vendidas, inválidas y totales.

4. **Actualizar prendas existentes (opcional):**
   - **Por defecto:** los códigos repetidos se omiten (solo se insertan los nuevos).
   - Si activas **"Actualizar prendas existentes disponibles"**: se actualiza descripción, precio base y origen **solo de prendas que siguen Disponibles**. Las **vendidas nunca se modifican**.

5. **Filas inválidas:** no se importan y se listan con número de fila y motivo (código vacío, descripción vacía, precio ≤ 0 o inválido, origen no reconocido, código repetido dentro del mismo archivo).

6. **Resumen final:** insertadas, actualizadas, omitidas por existir, omitidas por vendidas e inválidas.

> **Detalles técnicos:** archivo máximo 15 MB. Lector propio y liviano (sin Apache POI). Si el archivo no tiene las columnas obligatorias, está vacío o dañado, no se importa nada.

### 3.8 Configuración — Fondo de caja
- Se guarda un monto base en USD (ej. `$50.00`).
- Este monto **siempre queda en caja** para dar vuelto.
- Cada venta guarda el efectivo recibido y el vuelto calculado.
- **Efectivo esperado en caja hoy = fondo de caja + suma de totales de las ventas en efectivo de hoy.**

### 3.9 Exportar respaldo JSON
1. Ve a **Ajustes → Respaldo → Exportar respaldo (JSON)**.
2. Android te pide dónde guardar (por ejemplo, `Descargas`).
3. Nombre sugerido: `ms_saldos_respaldo_AAAAMMDD_HHMM.json`.
4. El archivo es **JSON legible** (indentado), puedes copiarlo a una PC o a la nube.
5. **Advertencia:** el respaldo incluye hashes de contraseñas (PBKDF2 + salt). Guárdalo en un lugar seguro.

### 3.10 Importar respaldo JSON
1. Ve a **Ajustes → Respaldo → Importar respaldo desde archivo**.
2. Elige un JSON exportado por esta misma app.
3. Se valida antes de tocar la base de datos.
4. Luego se reemplazan **todas** las prendas, ventas y usuarios en una transacción.
5. Si el archivo no es válido o no contiene un administrador activo, **no se cambia nada**.
6. Al terminar, la app cierra sesión para que ingreses con un usuario del respaldo.

### 3.11 Historial de respaldos
- Últimos 10 movimientos (exportado/importado, archivo, tamaño, fecha y usuario).
- Desde Ajustes se pueden ver y gestionar.

### 3.12 Cerrar sesión
- Desde cualquier pantalla: botón de logout en la barra superior o en Ajustes.
- Al cerrar la app (home), la sesión se pierde y al reabrir aparece Login.
- Al restaurar un respaldo, se cierra sesión automáticamente con aviso.

---

## 🛠️ 4. Flujo de Uso — Empleado

El empleado tiene acceso a **menos pantallas**, pero las mismas funciones básicas de operativa:

### 4.1 Qué puede hacer el empleado
- **Iniciar sesión** con sus credenciales.
- **Ver Dashboard** (resumen de ventas de hoy, stock disponible, caja de hoy).
- **Ingresar prendas** al inventario (Inventario → Escanear entrada).
- **Registrar y cobrar ventas** (Nueva venta): escanear prendas, carrito, efectivo recibido, vuelto, confirmar.
- **Verificador de códigos:** consultar si una prenda está registrada, disponible o ya vendida.
- **Cerrar sesión** al terminar.

### 4.2 Qué NO puede hacer el empleado
- **Editar o eliminar** prendas del inventario (oculto en la UI y bloqueado en el repositorio).
- **Importar Excel/CSV** (oculto).
- **Ver reportes** completos (oculto; solo ve el resumen del Dashboard).
- **Ajustar el fondo de caja** (oculto).
- **Crear o cambiar usuarios** (oculto).
- **Restaurar o exportar respaldos** (oculto).

### 4.3 Pantallas visibles para empleado
| Pantalla | Acceso |
|---|---|
| Login | ✅ |
| Dashboard | ✅ |
| Inventario (ver lista, buscar, filtrar) | ✅ |
| Nueva venta (escaneo, carrito, cobrar) | ✅ |
| Verificador | ✅ |
| Ajustes → Fondo de caja | ❌ |
| Ajustes → Usuarios | ❌ |
| Ajustes → Respaldo | ❌ |
| Reportes | ❌ (redirige a Dashboard) |

---

## 📊 5. Referencia Visual — Mockups

La imagen promocional muestra las 4 pantallas principales con datos de ejemplo:

<img src="https://raw.githubusercontent.com/darlock777/ms-saldos-liquidaciones/main/docs/presentacion/mockup_angulos_app.png" alt="MS Saldos y Liquidaciones - mockup 4 pantallas" width="100%" style="margin:12px 0;border-radius:8px;max-width:600px">

**De arriba a abajo, en los 4 celulares:**

1. **Incio (Dashboard):** KPIs (ventas $248.50, stock 128, efectivo esperado $348.50), accesos rápidos (Vender, Registrar entrada, Verificador, Importar Excel, Reportes, Ajustes).
2. **Inventario:** búsqueda, filtros por origen (MS Store / Redi Store), lista de prendas con código, descripción, precio y status (Disponible / Vendida).
3. **Nueva venta:** escáner activo, carrito con 3 prendas (precios base y finales diferenciados), pago en efectivo ($100 recibidos, total $85, vuelto $15), botón **Confirmar venta**.
4. **Reportes:** totales por período (hoy $248.50, semana $1,284.00, mes $4,920.50, histórico $12,480.00), gráfico de 7 días, caja de hoy ($348.50), stock por origen, ventas por origen, listado de prendas vendidas.

### Cómo regenerar la imagen (para desarrolladores)
Si se cambian textos, colores o datos, se edita `docs/presentacion/mockup.html` y se captura con Chrome:

```powershell
$chrome = "C:\Program Files\Google\Chrome\Application\chrome.exe"
$html = (Resolve-Path "docs\presentacion\mockup.html").Path
$url = "file:///" + ($html -replace '\\','/')
$out = (Join-Path (Get-Location) "docs\presentacion\mockup_angulos_app.png")
& $chrome --headless=new --disable-gpu --hide-scrollbars `
  --user-data-dir="$env:LOCALAPPDATA\Temp\opencode\chrome-mockup-profile" `
  --window-size=2560,1440 --force-device-scale-factor=1 `
  --screenshot="$out" "$url"
```

La app no depende de estos archivos; son solo de referencia visual.

---

## ⚠️ 6. Limitaciones y Consideraciones

- **Sin internet:** la app funciona 100 % offline. No envía datos a ningun servidor.
- **Formas de pago:** efectivo y transferencia (sin conciliación bancaria); no hay tarjeta, pagos mixtos ni crédito. **No se manejan vueltos**: se cobra el total exacto del carrito, ya con las rebajas.
- **Anulaciones:** se anula la venta completa (no por prenda suelta) y la venta anulada queda en el historial; no se borra.
- **Ganancia:** solo se calcula en prendas con costo registrado.
- **Firma del APK:** el APK de los Releases es debug; la firma propia de release está pendiente.
- **Google Drive:** la copia automática a la nube queda para la Fase 2; por ahora el respaldo es local y manual.
- **Sin facturación:** no se emiten comprobantes electrónicos, no hay impuestos, no hay integración con SUNAT u otros servicios tributarios.
- **Una prenda = un código único:** cada prenda tiene un código de barras alfanumérico de longitud variable (Code 128 recomendado para imprimir).
- **Cambio de precio registrado:** tanto admin como empleado pueden fijar un precio final distinto al vender; queda registrado quién lo hizo y el precio base original.
- **Respaldo local solo:** las copias automáticas son locales (en el celular). La sincronización en la nube (Google Drive, etc.) está planeada para una Fase 2.
- **Logo y mockups provisionales:** los archivos `logo_ms.png` y los mockups actuales son placeholder. Se reemplazan con los definitivos usando el mismo nombre de archivo.

---

## 📦 7. ¿Qué hacer si surge un problema?

| Síntoma | Posible causa | Solución |
|---|---|---|
| No entra a la app | Credenciales equivocadas | Verificar usuario y contraseña; usar las credenciales iniciales `admin`/`admin123` o `empleado`/`empleado123`. |
| No puedo editar una prenda | No soy admin | El rol está oculto; solo el administrador puede editar/eliminar. |
| Importar Excel falla | Columnas faltantes o formato inválido | Revisar que la primera fila tenga `codigo`, `descripcion`, `precio_base` (y opcionalmente `origen`). Usar el formato CSV/Xlsx de ejemplo. |
| El vuelto no coincide | Fondo de caja mal configurado | Ir a Ajustes → Fondo de caja y verificar el monto base. |
| El código no escanea | Iluminación baja o código dañado | Acercar el código, asegurar buena iluminación. El lector Bluetooth suele ser más confiable. |
| Se perdió la sesión | Cerró la app o restauró un respaldo | Volver a iniciar sesión con usuario y contraseña. |
| Quero respaldar mis datos | Exportar desde Ajustes → Respaldo → Exportar respaldo (JSON) | El archivo quedará en la ubicación que elijas (Descargas, etc.). |

---

## 🙏 8. Agradecimientos y Soporte

- **Desarrollado para:** tienda de ropa de liquidación con dos orígenes (MS Store / Redi Store).
- **Stack tecnológico:** Kotlin 2.0.21, AGP 8.7.3, Compose BOM 2024.12.01, Material 3, Room 2.6.1, Hilt 2.52, CameraX 1.4.1, ML Kit 17.3.0, DataStore 1.1.1, WorkManager 2.10.0.
- **Licencia:** Código fuente público en GitHub: https://github.com/darlock777/ms-saldos-liquidaciones
- **Soporte:** Para dudas o personalizar la app para otra tienda, consultar el precio de soporte (USD 20–25/mes).

---

## 📥 9. Enlaces de Interés

- **Repositorio fuente:** https://github.com/darlock777/ms-saldos-liquidaciones
- **Descargar APK debug:** https://github.com/darlock777/ms-saldos-liquidaciones/releases/latest
- **Ver releases:** https://github.com/darlock777/ms-saldos-liquidaciones/releases
- **Manual técnico (CONTEXTO.md):** docs/CONTEXTO.md del repositorio
- **Imagen promocional:** docs/presentacion/mockup_angulos_app.png

---

*Fin del manual. Este documento fue generado a partir del código fuente y las decisiones del proyecto. Última actualización: 29/12/2026.*