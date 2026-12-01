# Neon Mapper

## Obtener el APK (sin instalar Android Studio)
1. Crea una cuenta en github.com y un repositorio nuevo.
2. Sube el CONTENIDO de esta carpeta, incluida la carpeta oculta `.github`.
   Si no se sube, crea en la web el archivo `.github/workflows/apk.yml` y pega su contenido.
3. Pestaña Actions > "Compilar APK" > Run workflow.
4. Al terminar, descarga "NeonMapper-apk" (un zip con app-debug.apk) e instálalo.

Con Android Studio: abre la carpeta y usa Build > Build APK(s).

## Activar macros
Ajustes > Accesibilidad > Neon Mapper, y enciende "Macros activas" en la app.
En Android 13 o superior, si aparece "ajuste restringido": Ajustes > Apps > Neon Mapper >
menú de tres puntos > Permitir ajustes restringidos.

## Shizuku
1. Instala Shizuku (Play Store o github.com/RikkaApps/Shizuku/releases).
2. Inícialo: Android 11 o superior con "Depuración inalámbrica"; en versiones anteriores con ADB desde una PC o con root.
3. Abre Neon Mapper, toca el texto "Shizuku" y acepta el permiso.
4. En Macros, toca "Dar todos los permisos con Shizuku".
Hay que volver a iniciar Shizuku después de reiniciar el teléfono (sin root).

Si una resolución falla: espera 15 segundos. Si la confirmaste, desde ADB: `wm size reset` y `wm density reset`.
