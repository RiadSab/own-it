# own it

<img src="desktopApp/icons/own-it.png" alt="The own it icon: a wheel" width="96">

**A revision wheel for the technical things you learn, fed and quizzed by your AI assistant.**

You ask an assistant such as Claude or Codex a technical question, for example how `REQUIRES_NEW` works in Spring. The assistant answers and saves the key point as a card on your wheel. The card comes back the next day, then after 3, 7, 14, 30 and 60 days, as long as you remember it. Weeks later you ask the same thing again, in other words. This time the assistant recognizes the question, tells you that you asked it before, and asks you to answer first. Then it grades your answer and reschedules the card.

own it runs on Windows, macOS, Linux, Android and iOS from one Kotlin Multiplatform codebase. Your wheel stays on your devices: the phone syncs directly over Wi-Fi. A build configured with a relay can also sync through an encrypted connection when direct Wi-Fi fails. Sync needs no account.

<img src="images/desktop-wheel.png" alt="The desktop app: the wheel on the left, the card under the pointer on the right" width="72%"> <img src="images/phone-wheel.png" alt="The phone app: the wheel on top, the card under it" width="25%">

## Try it

### 1. Install

Open the [latest release](https://github.com/RiadSab/own-it/releases/latest) and pick your device. No build tools are needed.

| Device | File | How to open it |
|---|---|---|
| Windows | `own-it-windows-x64.msi` | Run the installer, then open **own-it** from Start. Windows may warn about an unknown publisher: choose **More info → Run anyway**. |
| Mac (Apple silicon) | `own-it-macos-arm64.dmg` | Drag **own-it** to Applications and open it. If Gatekeeper blocks the first launch, open **System Settings → Privacy & Security → Open Anyway** after trying to launch the app. [Apple’s instructions](https://support.apple.com/en-us/102445). |
| Ubuntu or Debian | `own-it-linux-amd64.deb` | `sudo apt install ./own-it-linux-amd64.deb`, then open **own-it** from the app menu. |
| Android | `own-it-android.apk` | Open it on the phone and allow the install when asked. |
| iOS simulator (Apple silicon Mac) | `own-it-ios-simulator-arm64.zip` | Unzip it and drag **own-it.app** onto a running simulator. |
| iPhone | `own-it-iphone-unsigned.ipa` | Sign it with your own Apple ID, for example with [xtool](https://github.com/xtool-org/xtool): `xtool install own-it-iphone-unsigned.ipa`. The [technical guide](TECHNICAL.md#ios-app) has the other ways to run on iOS. |

If Android rejects an update because the APK signature changed, sync your cards to the desktop before removing the old app. After installing the new APK, pair again to restore the cards.

### 2. Your first minute

1. On the empty wheel, choose **Try sample cards**. Three cards join the wheel, and one is due now.
2. Choose **Show answer**, then **Remembered**. The card moves three days ahead on the wheel.
3. Choose **Undo**. The card comes back.

Delete the sample cards from **All cards** when you are done.

### 3. Connect your assistant

1. In the desktop app, open **Settings → Connect assistant apps**.
2. Click **Connect** next to Claude Desktop, Claude Code, or Codex (the ChatGPT desktop app shares Codex's settings), then restart that app or start a new session.
3. Ask a technical question. The answer is saved as a card, and it appears on the wheel within seconds.
4. In a new chat, ask the same thing in other words. The assistant asks you to answer first, then grades you.
5. Ask *"Quiz me on what is due today."*

No assistant subscription? The [MCP Inspector](TECHNICAL.md#without-an-assistant-mcp-inspector) calls the same tools by hand.

### 4. Sync your phone

1. Keep the desktop app open. Use the same Wi-Fi for direct sync.
2. On the desktop, open **Settings → Pair a phone**. It shows a QR code.
3. On the phone, open **Settings → Pair a computer → Scan QR code**.

Cards and reviews now sync both ways. If the desktop shows **Allow sync through the internet**, turn it on before scanning to let the app use the relay when direct Wi-Fi fails. Keep both apps open to sync. See [Sync with a phone](TECHNICAL.md#sync-with-a-phone) for setup and troubleshooting.

## Run from source

You need a JDK 17 or newer. Android needs the Android SDK with API 37, and iOS needs an Apple silicon Mac with Xcode 26.4. The [requirements](TECHNICAL.md#requirements) have the details.

```bash
git clone https://github.com/RiadSab/own-it.git
cd own-it
```

| Target | Command |
|---|---|
| Desktop app | `./gradlew :desktopApp:run` |
| Android app | `./gradlew :androidApp:installDebug`, with an emulator or a device connected |
| iOS app | Open `iosApp/iosApp.xcodeproj` in Xcode, choose a simulator and click **Run** |
| MCP server on its own | `./gradlew :mcpServer:installDist` |
| Checks and tests | `./gradlew check` |

On Windows, use `gradlew.bat` instead of `./gradlew`. To keep your own cards apart while you try things, start the desktop app with an empty folder: `OWN_IT_DATA_DIR="$(pwd)/build/demo-wheel" ./gradlew :desktopApp:run`.

## How it is built

```mermaid
flowchart LR
    A[Assistant app] -- MCP over stdio --> D[desktopApp]
    D --> U[ui]
    P[androidApp] --> U
    I[iosApp] --> U
    U --> C[core]
    D --> C
    P <-- sync over HTTPS --> D
    I <-- sync over HTTPS --> D
```

- **Kotlin Multiplatform:** 82% of the app’s Kotlin code (7,530 of 9,150 non-blank lines) lives in `commonMain` and runs unchanged on Android, iOS and the desktop.
- **Compose Multiplatform:** every screen, including the wheel and its animation, is written once.
- **MCP:** the desktop app is also an MCP server, built with the official Kotlin MCP SDK. It gives assistants five tools: `asked_before`, `remember`, `record_answer`, `due_today` and `suggest_chapter`.
- **SQLDelight:** one database schema on every device. On the desktop, the app and the MCP server share the same file, so a card saved in a chat appears in the open app.
- **Ktor:** the phone and the computer sync over HTTPS. The desktop signs its own certificate, and the QR code tells the phone which certificate to trust.
- **Small platform code:** only the database drivers, the camera QR scanner, reminders, the HTTPS engines and the desktop's assistant connections are platform code, behind shared interfaces.
- **Quality:** the Kotlin coding conventions are enforced with ktlint, more than 380 automated tests run on every change, and GitHub Actions builds and starts each installer on Windows, macOS and Linux before a release.

The [technical guide](TECHNICAL.md) covers every feature, manual assistant setups, storage, the architecture and the tests.

## License

Apache License 2.0, see [LICENSE](LICENSE). The bundled fonts use the SIL Open Font License 1.1, as listed in the [technical guide](TECHNICAL.md#fonts).
