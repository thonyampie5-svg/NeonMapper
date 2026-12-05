# Red Macro Space

App Android (Kotlin, sin dependencias externas) inspirada en el panel "Game Space" y los "Pemicu AI" (disparadores IA) del video.

## Funciones
- **Panel flotante** (burbuja arrastrable) con marco neón negro/rojo, medidores CPU GHz / RAM / GPU (datos reales; "N/D" si el sistema no deja leerlos) y batería/temperatura.
- **Modo Diablo**: mantiene la pantalla encendida, pide limpieza de procesos en segundo plano y activa "No molestar".
- **Bloquear mensajes** (No molestar).
- **Macros**: secuencias de Toque, Pulsación larga, Deslizar y Esperar; repetición N veces o infinita; coordenadas elegidas tocando la pantalla.
- **Botones flotantes configurables**: crea todos los que quieras; cada uno ejecuta/detiene un macro; nombre, tamaño y color; se mueven con "Editar botones".
- **Disparadores IA**: marcas una región en pantalla (plantilla), eliges precisión (80–100 %) e intervalo mínimo (1–60 s) y acciones: tocar coordenada, tocar donde se detectó o ejecutar un macro. Botón "Probar" muestra el % de coincidencia.

## Permisos que pide
Superposición, Accesibilidad (para realizar los toques), Captura de pantalla (solo para los disparadores IA) y No molestar.

## Compilar el APK
1. Sube esta carpeta a un repositorio de GitHub (rama `main`).
2. El workflow `.github/workflows/build.yml` compila solo. El APK queda en Actions → Artifacts y en Releases → `latest` → `RedMacroSpace.apk` (enlace directo).
3. En local: `gradle assembleRelease` (JDK 17 + Android SDK 34) → `app/build/outputs/apk/release/app-release.apk`.

Nota: el proyecto no se pudo compilar en el entorno donde se escribió (sin Android SDK ni red a Maven), así que si Gradle marca algún error de compilación, pásalo tal cual para corregirlo.
