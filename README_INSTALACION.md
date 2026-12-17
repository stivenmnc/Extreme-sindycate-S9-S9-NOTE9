# Extreme Root Manager — Guía de Instalación y Uso

Sistema profesional para administrar, verificar y automatizar de forma segura el procedimiento **Extreme Syndicate Root** en **Samsung Galaxy S9, S9+ y Note9 (Snapdragon)**.

## Dispositivos compatibles
- **Galaxy S9**: `SM-G960U`, `SM-G960U1`, `SM-G960W`
- **Galaxy S9+**: `SM-G965U`, `SM-G965U1`, `SM-G965W`
- **Galaxy Note9**: `SM-N960U`, `SM-N960U1`, `SM-N960W`

*(Las variantes Exynos o modelos fuera de esta lista son bloqueadas automáticamente).*

---

## 1. Instalación de la aplicación Android
1. Compila o instala el APK generado desde Android Studio / Gradle:
   ```bash
   ./gradlew :app:assembleDebug
   ```
   El APK resultante se genera en `app/build/outputs/apk/debug/app-debug.apk`.
2. Instala el APK en el teléfono Samsung o en un dispositivo de control.

---

## 2. Instalación y ejecución de ExtremeRoot Bridge (Windows)
1. Instala **Python 3.10+** en Windows (incluyendo `tcl/tk`, activo por defecto en el instalador oficial de Python).
2. Instala **Android Platform Tools (`adb`)** y asegúrate de que `adb` esté disponible en el `PATH` del sistema (o copia `adb.exe` dentro de `C:\Users\<TuUsuario>\ExtremeRoot\`).
3. Instala los **Controladores USB oficiales de Samsung** en Windows.
4. Ejecuta el programa auxiliar:
   ```powershell
   cd windows_bridge
   python extreme_root_bridge.py
   ```
5. *(Opcional)* Para generar un `.exe` independiente en Windows:
   ```powershell
   pip install -r requirements.txt
   pyinstaller --onefile --windowed --name ExtremeRootBridge extreme_root_bridge.py
   ```

---

## 3. Estructura de carpetas `ExtremeRoot/`
Tanto en la app Android como en Windows se crea automáticamente:
```text
ExtremeRoot/
  S9/
  S9_PLUS/
  NOTE9/
  Drivers/
  Odin/
  Backups/
  Logs/
  Downloads/
    Firmware/
      G960U/
      G960U1/
      G960W/
      G965U/
      G965U1/
      G965W/
      N960U/
      N960U1/
      N960W/
    Combination/
    ExtremeSyndicate/
    BootSwap/
    RootInstaller/
    SuperSU/
    FlashFire/
    Heimdall/
    Verified/
    Quarantine/
```

---

## 4. Download Center 2.0 (Buscador, Source Manager y Heimdall ARM64)
- **Catálogos por modelo exacto**: selecciona `SM-G960U/U1/W`, `SM-G965U/U1/W` o `SM-N960U/U1/W`. El detector bloquea archivos de otros modelos y degradaciones incompatibles de bootloader.
- **Descargador integrado**: permite iniciar, pausar, reanudar (HTTP `Range`), cancelar, verificar tamaño y SHA-256, detectar archivos corruptos e importar desde **USB OTG**.
- **Source Manager**: añade URLs directas o repositorios GitHub, comprueba enlaces rotos o duplicados y registra procedencia. Los ejecutables desconocidos (`.exe`, `.bat`) se aíslan en `Downloads/Quarantine/`.
- **Heimdall ARM64**: consulta releases reales en `Benjamin-Dobell/Heimdall` e incluye guía de compilación manual para Termux y compatibilidad USB (`04E8:685D`).

---

## 5. Advanced Diagnostics 3.0 y Device Readiness Report
- **Detección USB OTG**: identifica dispositivos Samsung (`VID 04E8`, `PID 685D` Download Mode, `6860` MTP+ADB, `6865/6866` Modem/ADB) automáticamente.
- **Prueba de comunicación USB no destructiva**: lee descriptores USB e interfaces bulk tras conceder permiso OTG, sin escribir particiones ni asumir que Download Mode habilita flasheo directo con Heimdall.
- **Análisis Combination / Stock y Heimdall ARM64**: compara modelos y bits binarios del bootloader, verifica `arm64-v8a` / `heimdall` / `libusb` / Termux y genera el **DEVICE READINESS REPORT** exportable en `ExtremeRoot/Logs/`.

---

## 6. Conexión entre Android y Windows
- **Por cable USB (Recomendado)**:
  1. Activa **Depuración USB** en el Samsung y autoriza la huella RSA del PC.
  2. En `ExtremeRoot Bridge` pulsa **Activar USB adb reverse**.
  3. En la app Android ve a **Bridge PC**, selecciona `USB (adb reverse)`, pega el **Token Bridge** mostrado en Windows y pulsa **Conectar y sincronizar Bridge PC**.
- **Por Wi-Fi local**:
  1. Selecciona `Wi-Fi LAN` en la app Android, introduce la IP LAN mostrada en `ExtremeRoot Bridge`, el puerto `8765` y el **Token Bridge**.

---

## 5. Seguridad y procedimiento Extreme Syndicate
- Nunca se inventan ni descargan archivos de firmware desde fuentes desconocidas: importa tus paquetes originales (`.zip`, `.rar`, `.tar`, `.tar.md5`, `.img`, `.bat`, `.exe`, `.dll`) desde la pestaña **Paquetes**.
- Los archivos `.bat` y `.exe` se colocan en cuarentena y nunca se ejecutan automáticamente.
- El sistema verifica **SHA-256**, firma MD5 de `.tar.md5`, modelo exacto y revisión binaria del bootloader antes de habilitar el flasheo.
- No se intenta degradar el bootloader si la revisión binaria del dispositivo supera el rango soportado por Extreme Syndicate.
