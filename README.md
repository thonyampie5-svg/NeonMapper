# WHISKY XY — Cyber Edition

Proyecto Android nativo en Kotlin + Jetpack Compose.

## Requisitos
- Android Studio reciente (recomendado Ladybug o posterior).
- JDK 17.
- Android SDK Platform 35 y Build Tools instalados.
- Para instalar por USB: depuración USB activada y `adb` disponible.

## Abrir y compilar
1. Extrae el ZIP.
2. Abre la carpeta `WHISKY-XY` desde Android Studio.
3. Espera a que termine la sincronización de Gradle.
4. Pulsa Build > Build Bundle(s) / APK(s) > Build APK(s).
5. (Alternativa sin Android Studio) Sube la carpeta a GitHub: el workflow `.github/workflows/build-apk.yml` compila el APK y lo deja en Actions > Artifacts.
6. El APK estará en `app/build/outputs/apk/debug/app-debug.apk`.

## Instalación automática por ADB
Conecta el teléfono, acepta la autorización de depuración USB y ejecuta:
- Windows: `install.bat`
- Linux/macOS: `bash install.sh`

Los scripts requieren Gradle instalado y accesible como `gradle`, además de Android SDK y `adb` en PATH. También intentan generar el wrapper local para las siguientes compilaciones.

## Funciones de esta versión 1.0
- Dashboard Cyber Edition.
- Navegación entre módulos.
- Controles de sensibilidad X/Y de referencia.
- Asistente visual de práctica con interruptor de interfaz.
- Información básica del dispositivo y de memoria del proceso.
- Pantallas informativas de resolución, controles y ajustes.

## Límites importantes
Los valores X/Y son perfiles internos de WHISKY XY; no cambian automáticamente la sensibilidad del juego. El monitor FPS/CPU/RAM en vivo, el panel superpuesto, el keymapping y los cambios globales de resolución requieren implementación adicional y permisos/compatibilidad específicos. Esta versión no automatiza la puntería ni manipula Free Fire.

## Identificador
`com.whiskyxy.app`
