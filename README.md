# Dark Cat 4.0

## Novedades 4.0
- Imagen completa en pantalla estirada (sin recortes; densidad ajustada si hace falta)
- Ejes H y V independientes, con botones flotantes
- Maxima tasa de refresco que admita el panel (Shizuku)
- Booster: refresco, busqueda Wi-Fi/BT de fondo, ahorro de bateria, rendimiento sostenido (opcional)
- Menu flotante HUD con pestanas e indicadores; nueva pantalla de entrada

# Version 3.0

Panel de juego horizontal para Android 8+ usando Shizuku (sin root).

- Pantalla de entrada e interfaz horizontal estilo consola
- Menu flotante: memoria, temperatura de bateria, cronometro, liberar RAM, no molestar, mira, pantalla estirada
- Optimizadores: memoria, animaciones, tasa de refresco, no molestar, caches
- Tactil: perfiles de pulsacion larga / doble toque, ajuste Samsung (experimental), prueba tactil
- Inicio estilo PS5: mosaicos con los iconos de tus juegos, Jugar / Booster y jugar
- Lista de apps con iconos, busqueda y boton ABRIR
- Game Booster: anillo de RAM, liberar RAM, No molestar, modo rendimiento, animaciones (reversible)
- Sesion protegida: pantalla estirada al jugar y restaurada al salir del juego
- Menu flotante con multiplicador 1.01x-1.30x
- Logo nuevo

## Obtener el APK
GitHub Actions compila cada push a la rama `dark-cat` y publica `DarkCat.apk` en Releases.

## Uso
1. Instala Shizuku e inicialo (depuracion inalambrica en Android 11+).
2. Abre Dark Cat > Sistema > Shizuku > Autorizar.
3. Para el menu flotante, concede "mostrar sobre otras apps".

## Emergencia
Sistema > Restaurar todo, o `adb shell wm size reset`.
Usa "Restaurar todo" antes de desinstalar.
