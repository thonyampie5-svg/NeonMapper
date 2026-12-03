package com.darkmagic.core

enum class Profile(
    val title: String,
    val description: String,
    val refreshMillis: Long,
    val decorativeAnimations: Boolean,
) {
    BALANCED("BALANCED MODE", "Equilibrio entre fluidez de la app y consumo.", 1500, true),
    FPS("FPS MODE", "Sin animaciones decorativas en Dark Magic. Monitores activos.", 1000, false),
    POWER_SAVE("POWER SAVE", "Sin animaciones, lecturas espaciadas y menor refresco de la app.", 4000, false),
    BOOST("BOOST MODE", "Activa No molestar (con permiso) al abrir juegos y mantiene la pantalla encendida en Dark Magic.", 1000, true);

    companion object {
        fun from(name: String?): Profile = entries.firstOrNull { it.name == name } ?: BALANCED
    }
}

enum class Orientation(val title: String) {
    SYSTEM("Sistema"), PORTRAIT("Vertical"), LANDSCAPE("Horizontal");

    companion object {
        fun from(name: String?): Orientation = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

/** Ajustes individuales de un juego. Se guardan como texto simple. */
data class GameConfig(
    val profile: Profile = Profile.BALANCED,
    val doNotDisturb: Boolean = false,
    val orientation: Orientation = Orientation.SYSTEM,
    val reminderMinutes: Int = 0,
) {
    fun encode(): String = listOf(profile.name, doNotDisturb, orientation.name, reminderMinutes).joinToString("|")

    companion object {
        fun decode(text: String?): GameConfig {
            val p = text?.split("|") ?: return GameConfig()
            return GameConfig(
                profile = Profile.from(p.getOrNull(0)),
                doNotDisturb = p.getOrNull(1) == "true",
                orientation = Orientation.from(p.getOrNull(2)),
                reminderMinutes = p.getOrNull(3)?.toIntOrNull()?.coerceIn(0, 600) ?: 0,
            )
        }
    }
}
