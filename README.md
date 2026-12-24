# OPENMOUSE PRO — Android Edition

Proyecto Android basado en NeonMapper, adaptado como panel gaming para mouse y herramientas del sistema.

## Estado
- Se conserva el proyecto Android existente.
- GitHub Actions compila un APK Debug automáticamente.
- Incluye control de velocidad del puntero Android y herramientas existentes de Shizuku.
- **La velocidad del puntero no cambia el DPI/CPI físico del sensor.** El DPI real solo puede cambiarse si el mouse lo permite mediante un protocolo compatible o con el botón/software oficial del fabricante.
- La compatibilidad DPI por fabricante debe implementarse y probarse modelo por modelo; no es universal.

## Descargar el APK
1. Abre **Actions** en este repositorio.
2. Ejecuta **Android APK** con **Run workflow**, o espera a que termine el workflow.
3. Abre la ejecución completada.
4. En **Artifacts**, descarga `OPENMOUSE-PRO-apk`.
5. Extrae el ZIP y encontrarás `app-debug.apk`.

## Compilar en Android Studio
1. Clona el repositorio y ábrelo en Android Studio.
2. Configura JDK 17 y Android SDK.
3. Ejecuta **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
4. APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Compilar con Gradle
Desde la raíz, con Gradle 8.7, JDK 17 y Android SDK configurados:
```sh
gradle --no-daemon assembleDebug
```

## Instalación
Transfiere el APK al teléfono, ábrelo y permite instalar desde esa fuente si Android lo solicita. Para las funciones avanzadas, inicia Shizuku y concede permiso dentro de la app.

## Límites
- El APK de Actions es una compilación **debug**, no una versión firmada para Play Store.
- Shizuku no puede inventar soporte de DPI de hardware ausente.
- Los perfiles de sensibilidad de juegos son referencias locales/manuales; no modifican archivos del juego.
