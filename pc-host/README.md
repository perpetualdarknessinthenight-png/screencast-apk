# StreamSync PC Host (Windows `.exe`)

Programa ligero de escritorio para Windows (similar a *Proyección inalámbrica*) que recibe los comandos del **Control remoto interactivo** de la app Android **ScreenCast** por la red Wi-Fi/LAN local (puerto TCP `45454`).

No requiere instalar Python, Node.js ni Visual Studio: utiliza el compilador `.NET Framework 4.x` integrado en Windows 10 y Windows 11.

## 1. Generar `StreamSyncHost.exe`
1. Descarga o exporta el proyecto y abre la carpeta `pc-host/`.
2. Haz doble clic en **`build_exe.bat`**.
3. En menos de 2 segundos se creará **`StreamSyncHost.exe`**.

## 2. Permitir en el Firewall de Windows (si te lo solicita)
Al abrir `StreamSyncHost.exe` por primera vez, marca **Redes privadas** y pulsa **Permitir acceso**.
También puedes abrir el puerto TCP `45454` manualmente en PowerShell (Administrador):
```powershell
New-NetFirewallRule -DisplayName "StreamSync PC Host" -Direction Inbound -Protocol TCP -LocalPort 45454 -Action Allow -Profile Private
```

## 3. Usar junto con "Proyección inalámbrica" (Cast OS)
1. En el PC, abre **`StreamSyncHost.exe`** y anota la **IP** y puerto (ej. `192.168.1.50:45454`).
2. Para el video de pantalla, pulsa **Proyección inalámbrica (Win)** en el programa del PC y conéctate desde el celular mediante **Cast OS** (`ScreenCast` detecta la conexión automáticamente).
3. En la app móvil, pulsa **IP manual**, introduce la IP del PC y puerto `45454`, y abre la pestaña **Control** para controlar ratón, scroll, teclado con tildes/ñ, atajos (`Ctrl+C`, `Ctrl+V`, `Alt+Tab`, `F5`) y volumen/multimedia.

## Protocolo compatible
Mensajes JSON delimitados por salto de línea (`\n`) en TCP `45454`:
`TOUCH_MOVE`, `TAP`, `DOUBLE_TAP`, `RIGHT_CLICK`, `SCROLL`, `TEXT`, `KEY`, `NAV`, `MEDIA`, `PING`/`PONG`.
