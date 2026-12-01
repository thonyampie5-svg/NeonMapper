# Neon Mapper

Neon Mapper es una aplicación Android para automatizar acciones mediante macros y Shizuku.

## Descargar el APK

1. Abre la pestaña **Actions** del repositorio.
2. Selecciona el workflow **Compilar APK**.
3. Ejecuta **Run workflow**.
4. Cuando finalice, descarga el artefacto **NeonMapper-apk**.
5. Extrae el archivo `app-debug.apk` e instálalo en tu dispositivo Android.

## Compilar con Android Studio

1. Abre la carpeta del proyecto en Android Studio.
2. Espera a que Gradle sincronice las dependencias.
3. Ejecuta **Build > Build APK(s)**.

## Activar las macros

1. Abre **Ajustes > Accesibilidad**.
2. Busca **Neon Mapper** y activa **Macros activas**.

En Android 13 o superior, si Android muestra **Ajuste restringido**:

1. Abre **Ajustes > Apps > Neon Mapper**.
2. Selecciona el menú de tres puntos.
3. Activa **Permitir ajustes restringidos**.

## Configurar Shizuku

1. Instala Shizuku desde Google Play o desde su publicación oficial en GitHub.
2. Inicia Shizuku:
   - Android 11 o superior: usa **Depuración inalámbrica**.
   - Versiones anteriores: inicia Shizuku mediante ADB o root.
3. Abre Neon Mapper y selecciona el texto **Shizuku**.
4. Concede el permiso solicitado.
5. En la sección de macros, pulsa **Dar todos los permisos con Shizuku**.

Shizuku debe iniciarse nuevamente después de reiniciar el teléfono si no está configurado con root.

## Solución de problemas

Si una resolución de pantalla falla, espera aproximadamente 15 segundos antes de volver a intentarlo.

Si confirmaste una resolución y deseas restaurar los valores predeterminados desde ADB:

```bash
wm size reset
wm density reset
```
