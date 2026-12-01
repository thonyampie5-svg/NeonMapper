# GameBoost

## Obtener el APK
Descarga app-debug.apk desde Releases (gameboost-N).

## Uso
1. Instala Shizuku e inicialo (Depuracion inalambrica, Android 11+; en versiones anteriores, con una PC por ADB).
2. Abre GameBoost, pulsa "Conectar Shizuku" y acepta.
3. Anade tu juego, ajusta su perfil y pulsa "APLICAR Y JUGAR". La burbuja flotante abre el panel.
4. Al salir del juego (unos 6 segundos) todo se restaura. Cambiar a otra app tambien restaura.

## Si algo queda mal
Abre la app, conecta Shizuku y pulsa "Restaurar ahora". Si no puedes, por ADB:
    adb shell wm size reset
    adb shell wm density reset
    adb shell service call SurfaceFlinger 1022 f 1.0
Despues de un reinicio: inicia Shizuku y abre GameBoost; restaura los cambios pendientes.

## Limites
- No supera los Hz de la pantalla. No quita el limite de FPS propio de cada juego.
- La resolucion se cambia en todo el sistema mientras juegas.
- La saturacion usa funciones que algunos fabricantes bloquean; "Restaurar" la deja en 100%.
- Si Shizuku se detiene durante el juego, la restauracion automatica puede fallar.
