# Vista promocional de la interfaz

`mockup_angulos_app.png` es una imagen promocional de **MS Saldos y Liquidaciones** (2560 × 1440 px, 2K) que muestra cuatro celulares en distintos ángulos con las pantallas principales de la app:

1. **Inicio** — ventas del día, stock, caja de hoy y accesos rápidos.
2. **Inventario** — búsqueda, filtros y prendas disponibles/vendidas por origen.
3. **Nueva venta** — escáner, carrito con precio ajustado, pago en efectivo y vuelto.
4. **Reportes** — totales por período, gráfico de 7 días, caja de hoy y stock por origen.

Los datos mostrados son de ejemplo y coinciden entre pantallas (por ejemplo: ventas de hoy `$ 248.50`, fondo de caja `$ 100.00`, efectivo esperado `$ 348.50`).

## Cómo regenerarla

La imagen se construye con `mockup.html` (HTML + CSS con transformaciones 3D, sin dependencias externas) y se captura con Chrome en modo headless:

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

Si se cambian textos, colores o datos, basta editar `mockup.html` y volver a ejecutar el comando. La app no depende de estos archivos.
