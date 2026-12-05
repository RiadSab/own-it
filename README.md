# own it

A revision wheel for the technical things you learn.

You add what you learned. Each item joins the wheel after a fixed delay, and the wheel turns to the next item to revise. Through MCP, assistant apps such as Claude Desktop and the ChatGPT desktop app can save cards for you, and when you ask about a topic you already asked before, the assistant finds the old card and asks you to answer first.

## Modules

| Module | What it is |
|---|---|
| `core` | Shared logic, Kotlin Multiplatform for Android, iOS and the JVM |
| `ui` | Shared screens, Compose Multiplatform |
| `androidApp` | The Android app |
| `iosApp` | The Xcode project for the iPhone and iPad app |
| `desktopApp` | The desktop app for Windows, macOS and Linux |
| `mcpServer` | The MCP server that assistant apps start |

## Requirements

- JDK 17 or newer.
- For the Android app: the Android SDK with API 37. Point Gradle to it with `sdk.dir` in `local.properties` or with the `ANDROID_HOME` environment variable.
- For the iOS app: an Apple silicon Mac with Xcode 26.4 (the recommended version for the pinned Kotlin toolchain), an iOS simulator runtime, and a JDK available to Xcode. The app targets iOS 15 and later.

## Run

On Windows, use `gradlew.bat` instead of `./gradlew`.

- Desktop app: `./gradlew :desktopApp:run`
- Android app, on a connected device or a running emulator: `./gradlew :androidApp:installDebug`
- iOS app: open `iosApp/iosApp.xcodeproj` in Xcode, select the `iosApp` scheme and an iPhone or iPad simulator, and click Run. Xcode builds the Kotlin framework through the Gradle wrapper. To run on a device, select a development team under Signing & Capabilities and use a bundle identifier available to that team.
- MCP server: `./gradlew :mcpServer:installDist` builds the start script `mcpServer/build/install/mcpServer/bin/mcpServer` (`mcpServer.bat` on Windows). Assistant apps start this script and talk to it over standard input and output. It offers the tools `remember`, `asked_before`, `due_today` and `record_answer`.
- Code style, tests and Android lint: `./gradlew check`

On iOS, add a card with **Add card** and reopen the app to see it saved locally. To sync, open **Settings → Pair a phone** on the desktop and **Pair a computer** on iOS. On the same Wi-Fi, enter the desktop address and the eight-character code, then allow Local Network access when iOS asks. If the first connection times out during the prompt, try pairing again after granting access. The desktop app must stay open for sync. iOS uses typed pairing and the shared wheel, editor, review and Undo. Camera scanning, daily reminders and the share target are available on Android.

### Review a linked topic

Save a card with a question, an answer and a web address in the optional link field. Select it on the wheel and choose **Open reading**. When the card is due, return from the browser and choose **Mark revised**. The wheel moves to the next due card, and **Undo** restores the previous schedule. For example, the first reading of a database indexes card brings it back in 3 days at the same recall level. To practice recall, use **Show answer** and choose **Remembered** or **Forgot**.

Update both paired apps to sync reading reviews.

### Data storage

The desktop app and the MCP server keep the wheel in `again-and-again.db`, in the data folder of the OS:

| OS | Folder |
|---|---|
| Windows | `%APPDATA%\again-and-again` |
| macOS | `~/Library/Application Support/again-and-again` |
| Linux | `$XDG_DATA_HOME/again-and-again`, or `~/.local/share/again-and-again` |

Set the environment variable `AGAIN_AND_AGAIN_DATA_DIR` to use another folder, for example for a demo.

`remember` reuses an existing card for an identical question and answer under the same topic. When it finds related cards, it saves nothing until the assistant compares them. A separate concept can be saved with the compared card ids in `distinct_from` and an explanation in `distinction`. Rewording an existing question should reuse its card. Review dates and history are preserved.

After updating the MCP server, rebuild it with `./gradlew :mcpServer:installDist`, then fully quit and reopen the connected assistant app so it starts the updated server.

## Fonts

The shared UI bundles Caudex, Bricolage Grotesque, Caveat and Recursive (Latin subsets) in `ui/src/commonMain/composeResources/font`. They are licensed under the SIL Open Font License 1.1; the license texts are in `ui/src/commonMain/composeResources/files/licenses`.

## License

Apache License 2.0, see [LICENSE](LICENSE).
