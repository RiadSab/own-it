package dev.sabti.againandagain.core.assistant.connect

import java.io.IOException
import java.util.concurrent.TimeUnit

/** Runs another program, such as `claude`, for an assistant connection. */
fun interface CommandRunner {
    /** Runs [command] with [input] on its standard input, and returns its exit code, or `null` if it did not finish. */
    fun run(command: List<String>, input: String?): Int?
}

/** Runs commands as child processes, with their output discarded and a time limit. */
object ProcessCommandRunner : CommandRunner {
    private const val TIMEOUT_SECONDS = 30L

    override fun run(command: List<String>, input: String?): Int? = try {
        val process = ProcessBuilder(command)
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .apply {
                // Claude Code refuses some commands inside its own sessions, which it marks with these variables.
                environment().keys.removeAll { it.startsWith("CLAUDECODE") || it.startsWith("CLAUDE_CODE_") }
            }
            .start()
        process.outputStream.bufferedWriter().use { writer -> input?.let(writer::write) }
        if (process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            process.exitValue()
        } else {
            process.destroyForcibly()
            null
        }
    } catch (_: IOException) {
        null
    }
}
