# Dark Cat

Pantalla estirada para Android 8+ usando Shizuku (sin root).

## Obtener el APK (GitHub Actions)
1. Crea un repositorio en github.com y sube TODO el contenido de esta carpeta, incluida `.github`.
2. Abre la pestana **Actions** > **Compilar APK** (si no arranco sola: **Run workflow**).
3. Al terminar, descarga el artefacto **DarkCat-apk**; dentro esta `app-debug.apk`.

Si la carpeta `.github` no se sube desde el telefono, crea el archivo a mano con
**Add file > Create new file**, nombre `.github/workflows/apk.yml`, y pega su contenido.

Alternativa: abrir la carpeta en Android Studio > Build > Build APK.

## Uso
1. Instala Shizuku e inicialo (depuracion inalambrica en Android 11+).
2. Abre Dark Cat > Autorizar.
3. Elige el multiplicador (1.01x a 1.30x) y pulsa Activar.
4. Pulsa Mantener antes de 15 s; si no, la pantalla se restaura sola.

## Emergencia
El cambio puede persistir tras reiniciar. Para deshacerlo: boton Restaurar, o
`adb shell wm size reset`.
