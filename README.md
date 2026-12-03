# Dark Magic V2

App Android (Kotlin + Jetpack Compose + Material 3) sin root. minSdk 26 (Android 8).

## Compilar en GitHub (sin PC, desde el teléfono)

1. Crea una cuenta en github.com y un repositorio nuevo.
2. Sube el **contenido** de esta carpeta (incluida la carpeta oculta `.github`).
   Con Termux:

       pkg install git unzip gh
       termux-setup-storage
       unzip ~/storage/downloads/DarkMagic-V2.zip -d ~/
       cd ~/DarkMagic
       gh auth login
       git config --global user.name "Tu nombre"
       git config --global user.email "tu@correo.com"
       git init -b main && git add . && git commit -m "Dark Magic V2"
       gh repo create DarkMagic --private --source=. --push

3. En el repositorio abre **Actions > Compilar APK** y espera a que termine.
4. Descarga `DarkMagic-APK-Debug` o `DarkMagic-APK-Release` (sección Artifacts) y descomprime.

Si la compilación falla, copia el error del registro de Actions para corregirlo.

## Compilar en PC

Android Studio (versión reciente): *Open* > carpeta del proyecto, instala el SDK 35 y ejecuta:

    ./gradlew :core:test :app:assembleDebug :app:assembleRelease

Salida en `app/build/outputs/apk/`.

## Instalar en el Galaxy A16

1. Abre el APK desde "Mis archivos".
2. Permite "Instalar apps desconocidas" para esa app.
3. Si Samsung "Bloqueador automático" lo impide, está en Ajustes > Seguridad y privacidad.
   Desactívalo solo para instalar y vuelve a activarlo.

Debug y Release usan el mismo identificador: instala uno u otro.

## Firma Release

Sin configuración, el APK Release se firma con la clave debug (sirve para uso personal;
en GitHub esa clave cambia en cada ejecución, así que para actualizar habrá que desinstalar).
Para una firma fija:

    keytool -genkeypair -v -keystore release.keystore -alias darkmagic -keyalg RSA -keysize 2048 -validity 10000
    base64 -w0 release.keystore

Crea en el repositorio los secretos `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD`.
No subas el keystore al repositorio.

## Permisos

| Permiso | Para qué | Obligatorio |
|---|---|---|
| ACCESS_NETWORK_STATE | Estado de Wi-Fi/red | Automático |
| POST_NOTIFICATIONS | Recordatorios | No |
| Acceso a No molestar | Silenciar al jugar | No |
| Modificar ajustes del sistema | Bloqueo de rotación | No |

Sin Internet, sin almacenamiento, sin QUERY_ALL_PACKAGES, sin servicios permanentes.

## Límites reales de Android sin root

| Función | Comportamiento |
|---|---|
| FPS | Solo mide la interfaz de Dark Magic, no otros juegos |
| Uso total de CPU | No accesible; se muestran frecuencias si el sistema lo permite |
| Carga/frecuencia GPU | Normalmente "No accesible" |
| Sensores térmicos | Batería y estado térmico; zonas extra solo si son legibles |
| Resolución / DPI | Solo información y acceso a Ajustes |
| Ventilador / aceleración táctil | No existe control; se ofrece guía y prueba táctil |
| Grabación de pantalla | Instrucciones para el grabador del sistema |
| Boost | No molestar, refresco de la ventana propia, pantalla encendida. No aumenta FPS garantizados |
| Termux | Solo se usa, opcionalmente, para subir el proyecto a GitHub |

No molestar, rotación y recordatorio por juego se restauran al volver a Dark Magic.

## Novedades 2.1

- Siempre en vertical. Logo propio nuevo.
- Menú flotante, 6 miras con color, tamaño y posición X/Y.
- Con Shizuku: macros de toques, saturación (solo reducir), modo píxel por juego, DPI de pantalla con reversión y velocidad del puntero.
- No incluye filtro cartoon ni cambia la sensibilidad interna de los juegos.
- Permisos nuevos: mostrarse sobre otras apps, servicio en primer plano (solo con el menú activo) y Shizuku (opcional).
- Recuperación de pantalla: `wm size reset` y `wm density reset` eliminan cualquier cambio.
