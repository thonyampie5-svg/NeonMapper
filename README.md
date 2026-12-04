# Dark Cat 2.0

Panel de juego horizontal para Android 8+ usando Shizuku (sin root).

- Pantalla de entrada e interfaz horizontal estilo consola
- Menu flotante: memoria, temperatura de bateria, cronometro, liberar RAM, no molestar, mira, pantalla estirada
- Optimizadores: memoria, animaciones, tasa de refresco, no molestar, caches
- Tactil: perfiles de pulsacion larga / doble toque, ajuste Samsung (experimental), prueba tactil
- Biblioteca de juegos

## Obtener el APK
GitHub Actions compila cada push a la rama `dark-cat` y publica `DarkCat.apk` en Releases.

## Uso
1. Instala Shizuku e inicialo (depuracion inalambrica en Android 11+).
2. Abre Dark Cat > Sistema > Shizuku > Autorizar.
3. Para el menu flotante, concede "mostrar sobre otras apps".

## Emergencia
Sistema > Restaurar todo, o `adb shell wm size reset`.
Usa "Restaurar todo" antes de desinstalar.
