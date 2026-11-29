# again&again

A revision wheel for the technical things you learn.

You add what you learned. Each item joins the wheel after a fixed delay, and the wheel turns to the next item to revise. Through MCP, assistant apps such as Claude Desktop and the ChatGPT desktop app can save cards for you, and when you ask about a topic you already asked before, the assistant finds the old card and asks you to answer first.

> Status: early development. The project setup is done; the wheel itself comes next (see the [plan](docs/PLAN.md)).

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
- MCP server: `./gradlew :mcpServer:run` (it has no tools yet)
- Code style, tests and Android lint: `./gradlew check`

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Plan](docs/PLAN.md)
- [Decisions](docs/DECISIONS.md)

## License

Apache License 2.0, see [LICENSE](LICENSE).
