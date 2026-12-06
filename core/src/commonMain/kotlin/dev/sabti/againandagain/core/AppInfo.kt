package dev.sabti.againandagain.core

/** Facts about the app that every module shows the same way. */
object AppInfo {
    /** The name people see (D-076). */
    const val NAME = "own it"

    /** The name of the installed app, its folders and files, the MCP server and the pairing offer (D-095). */
    const val TECHNICAL_NAME = "own-it"

    /**
     * The technical name before D-095. A wheel and assistant entries saved under it are carried over to
     * [TECHNICAL_NAME] the first time the new name is used.
     */
    const val LEGACY_TECHNICAL_NAME = "again-and-again"

    /** The version of the app, shared by all targets. */
    const val VERSION = "1.0.2"
}
