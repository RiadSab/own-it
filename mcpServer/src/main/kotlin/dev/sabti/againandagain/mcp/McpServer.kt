package dev.sabti.againandagain.mcp

import dev.sabti.againandagain.core.AppInfo
import dev.sabti.againandagain.core.assistant.AssistantTools
import dev.sabti.againandagain.core.assistant.ToolReply
import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.server.ServerOptions
import io.modelcontextprotocol.kotlin.sdk.server.StdioServerTransport
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.ServerCapabilities
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import io.modelcontextprotocol.kotlin.sdk.types.ToolAnnotations
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.io.Sink
import kotlinx.io.Source

/** Builds the MCP server that offers the [tools] to assistant apps. */
fun createMcpServer(tools: AssistantTools): Server {
    val server = Server(
        Implementation(name = AppInfo.TECHNICAL_NAME, version = AppInfo.VERSION, title = AppInfo.NAME),
        ServerOptions(capabilities = ServerCapabilities(tools = ServerCapabilities.Tools(listChanged = false))),
        instructions = tools.instructions,
    )
    tools.tools.forEach { tool ->
        server.addTool(
            name = tool.name,
            description = tool.description,
            inputSchema = ToolSchema(properties = tool.properties, required = tool.required),
            toolAnnotations = ToolAnnotations(readOnlyHint = tool.readOnly, openWorldHint = false),
        ) { request ->
            val reply = try {
                tools.call(tool.name, request.arguments)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                // Standard output belongs to MCP, so the details go to standard error.
                exception.printStackTrace()
                ToolReply("The wheel could not complete ${tool.name}: ${exception.message}", isError = true)
            }
            CallToolResult(content = listOf(TextContent(reply.text)), isError = reply.isError)
        }
    }
    return server
}

/** Serves MCP messages read from [input] and written to [output] until the assistant app closes the connection. */
suspend fun Server.serve(input: Source, output: Sink) {
    val session = createSession(StdioServerTransport(input = input, output = output))
    val closed = Job()
    session.onClose { closed.complete() }
    closed.join()
}
