package dev.sabti.againandagain.mcp

import dev.sabti.againandagain.core.AppInfo

/**
 * Entry point of the MCP server that assistant apps start over stdio.
 *
 * Standard output is reserved for MCP messages, so status lines go to standard error.
 */
fun main() {
    System.err.println("${AppInfo.TECHNICAL_NAME} MCP server ${AppInfo.VERSION}: no tools yet.")
}
