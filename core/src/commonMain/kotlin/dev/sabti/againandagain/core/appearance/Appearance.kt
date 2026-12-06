package dev.sabti.againandagain.core.appearance

/** Whether the app is light or dark on this device (D-089). Each device keeps its own choice; it is not synced. */
enum class Appearance {
    /** The light paper colors, whatever the system uses. */
    LIGHT,

    /** The dark brown colors, whatever the system uses. */
    DARK,

    /** Light or dark, following the system's setting. */
    SYSTEM,
    ;

    companion object {
        /** The appearance before the user picks one. */
        val DEFAULT: Appearance = LIGHT

        /** Reads a stored [name], falling back to [DEFAULT] when nothing is stored or the value is unknown. */
        fun fromStored(name: String?): Appearance = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
