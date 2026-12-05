package dev.sabti.againandagain.core

/** Facts about the app that every module shows the same way. */
object AppInfo {
    /** The name people see (D-076). */
    const val NAME = "own it"

    /**
     * The name of folders, files, the MCP server and the pairing offer. It keeps the first name of the app, so that
     * existing data and assistant setups keep working (D-076).
     */
    const val TECHNICAL_NAME = "again-and-again"

    /** The version of the app, shared by all targets. */
    const val VERSION = "0.1.0"
}
