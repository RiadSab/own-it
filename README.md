# again&again

A revision wheel for the technical things you learn.

You add what you learned. Each item joins the wheel after a fixed delay, and the wheel turns to the next item to revise. Through MCP, assistant apps such as Claude Desktop and the ChatGPT desktop app can save cards for you, and when you ask about a topic you already asked before, the assistant finds the old card and asks you to answer first.

> Status: early development. The project setup is done; the wheel itself comes next.

## Modules

| Module | What it is |
|---|---|
| `core` | Shared logic, Kotlin Multiplatform for Android and the JVM |
| `ui` | Shared screens, Compose Multiplatform |
| `androidApp` | The Android app |
| `desktopApp` | The desktop app for Windows, macOS and Linux |
| `mcpServer` | The MCP server that assistant apps start |

## Requirements

- JDK 17 or newer.
- For the Android app: the Android SDK with API 37. Point Gradle to it with `sdk.dir` in `local.properties` or with the `ANDROID_HOME` environment variable.

## Run

On Windows, use `gradlew.bat` instead of `./gradlew`.

- Desktop app: `./gradlew :desktopApp:run`
- Android app, on a connected device or a running emulator: `./gradlew :androidApp:installDebug`
- MCP server: `./gradlew :mcpServer:installDist` builds the start script `mcpServer/build/install/mcpServer/bin/mcpServer` (`mcpServer.bat` on Windows). Assistant apps start this script and talk to it over standard input and output. It offers the tools `remember`, `asked_before`, `due_today` and `record_answer`.
- Code style, tests and Android lint: `./gradlew check`

The desktop app and the MCP server keep the wheel in `again-and-again.db`, in the data folder of the OS:

| OS | Folder |
|---|---|
| Windows | `%APPDATA%\again-and-again` |
| macOS | `~/Library/Application Support/again-and-again` |
| Linux | `$XDG_DATA_HOME/again-and-again`, or `~/.local/share/again-and-again` |

Set the environment variable `AGAIN_AND_AGAIN_DATA_DIR` to use another folder, for example for a demo.

`remember` reuses an existing card for an identical question and answer under the same topic. When it finds related cards, it saves nothing until the assistant compares them. A separate concept can be saved with the compared card ids in `distinct_from` and an explanation in `distinction`. Rewording an existing question should reuse its card. Review dates and history are preserved.

After updating the MCP server, rebuild it with `./gradlew :mcpServer:installDist`, then fully quit and reopen the connected assistant app so it starts the updated server.

## License

Apache License 2.0, see [LICENSE](LICENSE).
