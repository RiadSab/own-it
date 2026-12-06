# own it: technical guide

This guide holds the details behind the [README](README.md): every feature, every way to run and connect the app, how sync and storage work, and how the code is organized. The README is the short version for trying the app.

## Contents

- [What it does](#what-it-does)
- [Requirements](#requirements)
- [Run each target](#run-each-target)
- [Connect an assistant app](#connect-an-assistant-app)
- [Try the key features](#try-the-key-features)
- [Data storage](#data-storage)
- [Architecture](#architecture)
- [Build and test](#build-and-test)
- [Fonts](#fonts)

## What it does

- **The wheel.** Cards sit on a half-wheel. The pointer shows the next card to revise, and due cards are highlighted. Turn it by dragging, scrolling, tapping a card, or with the keyboard (arrows, Page Up/Down, Home, End). A new card joins the wheel after a delay you choose (1 day by default).
- **Reviews.** Show the answer, then choose **Remembered** or **Forgot**. A remembered card waits 3, 7, 14, 30, then 60 days. A forgotten card comes back the next day and starts again. **Undo** restores the previous schedule. A card remembered at the 60-day review is learned and leaves the wheel.
- **Assistant tools.** The MCP server gives assistant apps five tools: `asked_before`, `remember`, `due_today`, `record_answer` and `suggest_chapter`. It warns the assistant before it saves a duplicate of an existing card. The desktop app connects Claude Desktop, Claude Code, Codex and the ChatGPT desktop app itself, from **Settings → Connect assistant apps**.
- **Chapters.** Cards that belong together, such as every card about one system's architecture, can become one chapter: one item on the wheel, revised as a whole. The app suggests chapters from cards that share a topic, and the assistant can suggest them too. A chapter can be split back into its cards.
- **Linked reading.** A card can hold a web link. **Open reading** opens it, and **Mark revised** counts the reading as a review.
- **Phone sync.** The desktop app pairs with the Android or iOS app over the local network, with a QR code or a typed code. Cards and reviews merge both ways, over HTTPS: the desktop signs its own certificate, and the phone accepts only the certificate whose fingerprint the QR code carries.
- **Android extras.** A daily reminder and sharing a page from any app to create a card.
- **Light or dark.** The app is light by default. Settings → Appearance switches it to dark or to the system's setting, on each device.

## Requirements

- **All targets:** a JDK, version 17 or newer, with `JAVA_HOME` set or `java` on the `PATH`. The Gradle wrapper downloads Gradle itself.
- **Android:** the Android SDK with platform API 37. Point Gradle to it with `sdk.dir=/path/to/Android/Sdk` in `local.properties` at the project root, or with the `ANDROID_HOME` environment variable. A device or emulator with Android 7.0 (API 24) or newer.
- **iOS:** an Apple silicon Mac with Xcode 26.4 (the recommended version for the pinned Kotlin toolchain), an iOS simulator runtime, and a JDK available to Xcode. The app targets iOS 15 and later.
- **MCP Inspector (optional):** Node.js 22.23.4+, 24.22.1+ or 26.12.1+.

Clone the repository and open a terminal in its folder:

```bash
git clone https://github.com/RiadSab/own-it.git
cd own-it
```

On Windows, use `gradlew.bat` instead of `./gradlew` in every command below.

## Run each target

### Desktop app (Windows, macOS, Linux)

```bash
./gradlew :desktopApp:run
```

To try the app without touching your own wheel, give it an empty demo folder with the `OWN_IT_DATA_DIR` environment variable. Use an absolute path:

```bash
OWN_IT_DATA_DIR="$(pwd)/build/demo-wheel" ./gradlew :desktopApp:run
```

On Windows PowerShell:

```powershell
$env:OWN_IT_DATA_DIR = "$PWD\build\demo-wheel"; .\gradlew.bat :desktopApp:run
```

### Android app

Start an emulator or connect a device with USB debugging, then:

```bash
./gradlew :androidApp:installDebug
```

Open **own it** from the launcher.

### iOS app

Open `iosApp/iosApp.xcodeproj` in Xcode, select the `iosApp` scheme and an iPhone or iPad simulator, and click Run. Xcode builds the Kotlin framework through the Gradle wrapper. To run on a device, select a development team under Signing & Capabilities and use a bundle identifier available to that team.

iOS uses the shared wheel, editor, review, Undo and chapters, and pairs by scanning the QR code with the camera or by typing the code. Daily reminders and the share target are on Android only.

Without a Mac, a physical iPhone can run the unsigned `own-it-iphone-unsigned.ipa` from the [latest release](https://github.com/RiadSab/own-it/releases/latest), signed with your own Apple ID. One way is [xtool](https://github.com/xtool-org/xtool), on Linux, Windows (WSL) or macOS: run `xtool auth login` once, connect the iPhone by USB, then run `xtool install own-it-iphone-unsigned.ipa`. On the iPhone, trust your developer profile in **Settings → General → VPN & Device Management**, and turn on **Developer Mode** if iOS asks. With a free Apple ID, the app opens for 7 days before it needs installing again.

#### Sync the simulator with the desktop app on the same Mac

The simulator has no camera, so it pairs with a typed code. One Mac is enough to see a card cross from the desktop to the iPhone app:

1. In a terminal, start the desktop app with a demo wheel, so your own cards are not touched:

   ```bash
   OWN_IT_DATA_DIR="$(pwd)/build/demo-wheel" ./gradlew :desktopApp:run
   ```

   If macOS asks whether `java` may accept incoming network connections, click **Allow**.
2. In the desktop app, add a card, then open **Settings → Pair a phone**. Keep this screen open.
3. Run the iOS app in the simulator from Xcode. Tap **Pair** in the banner at the top.
4. Type the first address that the desktop shows, for example `https://192.168.1.20:53217`, and the eight-character code, then tap **Pair**. If iOS asks for Local Network access, allow it.
5. The simulator says **Paired with the computer.** and the desktop's card appears on its wheel. Review it in the simulator; the desktop shows the new review date within a few seconds.

### MCP server

```bash
./gradlew :mcpServer:installDist
```

This builds the start script `mcpServer/build/install/mcpServer/bin/mcpServer` (`mcpServer.bat` on Windows). You don't run it yourself: an assistant app or the MCP Inspector starts it and talks to it over standard input and output. It uses the same wheel as the desktop app on that computer, so a card saved from a chat appears in the open desktop app.

After you change or update the server, run `installDist` again, then fully quit and reopen the assistant app so it starts the new build.

## Connect an assistant app

### From the desktop app

1. Start the desktop app (see [Desktop app](#desktop-app-windows-macos-linux)).
2. Open **Settings → Connect assistant apps**.
3. Click **Connect** next to **Claude Desktop**, **Claude Code**, or **Codex and the ChatGPT desktop app**.
4. Do what the screen says: quit Claude Desktop completely and open it again, or start a new Claude Code, Codex or ChatGPT desktop session.

Each row shows **connected**, **not connected**, **not found** or **needs update**. The entry the app writes starts the desktop app itself with `--mcp`, using the installed launcher or, when running from Gradle, the current Java runtime and classpath. Started that way, the app opens no window and serves the wheel over standard input and output. If you started the app with `OWN_IT_DATA_DIR`, the entry passes that folder on, so the assistant uses the same wheel.

| App | What **Connect** changes |
|---|---|
| Claude Desktop | Adds `own-it` under `mcpServers` in `claude_desktop_config.json`: `~/Library/Application Support/Claude` (macOS), `%APPDATA%\Claude` (Windows) or `~/.config/Claude` (Linux). |
| Claude Code | Runs `claude mcp add-json --scope user own-it` with `alwaysLoad`, so new sessions wait for the wheel's tools. The app looks for `claude` on the `PATH` (`claude.exe` on Windows). |
| Codex and the ChatGPT desktop app | Adds an `[mcp_servers.own-it]` table to `~/.codex/config.toml`, or to `config.toml` in `CODEX_HOME`. The Codex CLI, its IDE extension and the ChatGPT desktop app share this file. |

Before it changes a file, the app keeps the previous version next to it as `<file name>.own-it.bak`, and it never rewrites a file it cannot read safely. **Disconnect** removes only the wheel's entry. If you rebuild or move the app, the row says **needs update**; click **Update**.

The last card on the screen, **Other assistant apps**, shows a ready-to-copy `mcpServers` block for any other client that starts local MCP servers. ChatGPT on the web connects only to remote MCP servers, so it cannot start the wheel.

### Without an assistant: MCP Inspector

The MCP Inspector calls the tools by hand, so you can try the server without any assistant subscription.

```bash
npx @modelcontextprotocol/inspector mcpServer/build/install/mcpServer/bin/mcpServer
```

On Windows:

```powershell
npx @modelcontextprotocol/inspector cmd /c mcpServer\build\install\mcpServer\bin\mcpServer.bat
```

The Inspector prints a local address with an access token. Open that address, connect, and open the **Tools** tab. To use the demo wheel, add `-e OWN_IT_DATA_DIR="$(pwd)/build/demo-wheel"` before the script path. A short run:

1. Call `remember` with topic `Spring transactions`, question `What does REQUIRES_NEW do?` and answer `It suspends the current transaction and runs the method in a new one.` The result says when the card is first reviewed.
2. Call `asked_before` with the keywords `["REQUIRES_NEW", "propagation"]`. It returns the card, with the date it was saved.
3. Call `remember` again with the same topic and a reworded question. Instead of saving, it returns the related card and asks for a comparison.
4. Call `record_answer` with the card's id and `remembered` set to `true`. The result gives the next review date.

### Manual setup

The steps below connect the standalone MCP server from [MCP server](#mcp-server) by hand, for example on a computer where you don't run the desktop app. They all need the absolute path of the start script. Print it from the project folder:

```bash
echo "$(pwd)/mcpServer/build/install/mcpServer/bin/mcpServer"
```

On Windows, the script is `<project folder>\mcpServer\build\install\mcpServer\bin\mcpServer.bat`.

#### Claude Desktop

Claude Desktop runs on macOS, Windows and Linux. In Claude Desktop, open the **Claude** menu in the system menu bar, then **Settings… → Developer → Edit Config**. This opens `claude_desktop_config.json`. Add the server under `mcpServers`, with your own absolute path:

```json
{
  "mcpServers": {
    "own-it": {
      "command": "/absolute/path/to/own-it/mcpServer/build/install/mcpServer/bin/mcpServer"
    }
  }
}
```

On Windows, start the script through `cmd`, and double every backslash:

```json
{
  "mcpServers": {
    "own-it": {
      "command": "cmd",
      "args": ["/c", "C:\\path\\to\\own-it\\mcpServer\\build\\install\\mcpServer\\bin\\mcpServer.bat"]
    }
  }
}
```

Save the file, then quit Claude Desktop completely and open it again. The server name `own-it` is the project's technical name, so the tools appear as `own-it` in the app's connector list.

If the server doesn't connect, read its log: `mcp-server-own-it.log` in `~/Library/Logs/Claude` (macOS), `%APPDATA%\Claude\logs` (Windows) or `~/.config/Claude/logs` (Linux). If it says Java is not found, add an `env` block next to `command` with `"JAVA_HOME": "/path/to/your/jdk"`.

#### Claude Code

These steps apply to the CLI and to Code sessions inside Claude Desktop. Register the wheel with `alwaysLoad` so Claude Code waits up to five seconds for its tools before sending the first prompt. By default this setup applies to the current project. Add `--scope user` after `add-json` to use it in every project. [Claude Code MCP setup](https://code.claude.com/docs/en/mcp#exempt-a-server-from-deferral)

On macOS or Linux, replace the example path with the absolute launcher path printed above.

```bash
claude mcp add-json own-it '{"type":"stdio","command":"/absolute/path/to/own-it/mcpServer/build/install/mcpServer/bin/mcpServer","alwaysLoad":true}'
```

On Windows, run this in PowerShell from the project folder, outside a Claude Code session. Piping the JSON needs Claude Code v2.1.327 or later.

```powershell
$launcher = (Resolve-Path -LiteralPath '.\mcpServer\build\install\mcpServer\bin\mcpServer.bat').Path
@{
    type = 'stdio'
    command = 'cmd'
    args = @('/c', $launcher)
    alwaysLoad = $true
} | ConvertTo-Json -Compress | claude mcp add-json own-it -
```

If you already registered the server, add `"alwaysLoad": true` alongside `"command"` in the existing `own-it` entry. Claude Code stores user and local entries in `~/.claude.json` (`%USERPROFILE%\.claude.json` on Windows). A local entry is under the project's path in `projects`. A project-scoped entry is in the project's `.mcp.json`.

Start a new Code session and check that `/mcp` shows `own-it` connected. If Claude answered a question before the server connected, return to that chat once the connection is ready and ask *“Use the own it `remember` tool to save the key point of your last answer.”* After a successful save, the card appears in **All cards** within a few seconds. Its first review is tomorrow with the default delay.

#### Codex and the ChatGPT desktop app

```bash
codex mcp add own-it -- "$(pwd)/mcpServer/build/install/mcpServer/bin/mcpServer"
```

Check it with `codex mcp list`, or with `/mcp` in the Codex terminal UI. The ChatGPT desktop app reads the same configuration.

#### Other assistant apps

Any MCP client that can start a local stdio server can use the same start script as its command.

## Try the key features

### On the desktop, without an assistant

1. Start the desktop app on the demo wheel (see [Desktop app](#desktop-app-windows-macos-linux)).
2. Open **Settings** and set **A new card joins the wheel** to **Right away**, so new cards are due at once.
3. Click **Add card**. Enter a topic, a question and an answer, and save. On an empty wheel, **Try sample cards** adds three ready-made cards instead. Add two more cards with the same topic, for example `Systole architecture`.
4. The card under the pointer shows its question. Click **Show answer**, then **Remembered**. The wheel turns to the next due card, and the reviewed card moves 3 days ahead. Click **Undo** to bring it back.
5. Turn the wheel with the arrow keys, the mouse wheel or by dragging. When the selected card shares its topic with other cards, the app shows **Make a chapter?**. Click it, check the cards, and click **Create chapter**. The cards become one item, revised with all its questions at once. Open the chapter from **All cards** to rename it or **Split into cards**.
6. Add a card with a web address in **Link (optional)**. Select it and click **Open reading**, then **Mark revised** when it is due.

### With an assistant

Use Claude Desktop, Claude Code, Codex or the ChatGPT desktop app, connected as above. Start the desktop app without `OWN_IT_DATA_DIR`, so it opens the same wheel as the server, and set **A new card joins the wheel** to **Right away** to see new cards due at once.

1. Ask a technical question, for example *"How does REQUIRES_NEW propagation work in Spring?"*. The assistant first calls `asked_before`, finds nothing, answers, then calls `remember`. The new card appears in the desktop app.
2. In a new chat, ask the same thing in other words, for example *"What happens to the outer transaction when a method uses REQUIRES_NEW?"*. The assistant tells you that you asked this before and when, and asks you to answer first. Answer, and it grades you and calls `record_answer`. The card's next review date changes in the app.
3. Ask *"Quiz me on what is due today"*. The assistant calls `due_today` and asks the questions one at a time.
4. Ask a few questions about one subject. When several saved cards cover it, the assistant calls `suggest_chapter`, and the desktop app shows the chapter with **Suggested by your assistant.**

### Sync with a phone

1. Install the Android app (or run the iOS app). Keep both apps open to exchange cards. Direct sync uses the same Wi-Fi network.
2. On the desktop, open **Settings → Pair a phone**. It shows a QR code, the computer's addresses and an eight-character code. Enable **Allow sync through the internet** before scanning if you want automatic fallback to the relay.
3. On the phone, open **Settings → Pair a computer → Scan QR code**, and allow the camera when asked. Without a camera, type the address and the code; the desktop lists its Wi-Fi or Ethernet address first. On iOS, allow Local Network access when asked; if the first connection times out during that prompt, pair again.
4. Cards and reviews now sync both ways. Review a card on the phone and watch it move on the desktop.

Sync runs over HTTPS on port 53217. The desktop creates its own certificate on first start and keeps it in its local settings. The QR code carries the certificate's SHA-256 fingerprint, so the phone accepts that certificate and no other. With a typed code there is no fingerprint to compare: the phone trusts the certificate it sees while pairing and pins it from then on. A phone paired with an older version, which used plain HTTP, asks to pair again.

For direct Wi-Fi sync, check that both devices are on the same network. The computer's firewall must accept TCP port 53217 from that network: on Ubuntu with `ufw`, run `sudo ufw allow from 192.168.1.0/24 to any port 53217 proto tcp` with your network's range, and on Windows allow Java when Windows Defender Firewall asks. Public and café Wi-Fi networks often stop devices from reaching each other; a phone hotspot or a home network works instead.

### Host an optional sync relay on Ubuntu

The desktop and phone open outbound WebSockets to your relay on port 443. The relay forwards the existing TLS connection between the apps. The phone still checks the desktop certificate fingerprint from the QR code. The relay sees connection metadata and forwards encrypted frames in memory. It has no card database, backups or pending updates. Both apps must be open to exchange changes. Review on the phone offline and sync next time both apps are open.

Use one relay process and a hostname such as `relay.example.com` pointing at the VPS. If the VPS already runs a reverse proxy for another app, add a virtual host to that proxy. The relay's Java process listens only on loopback by default. Choose a free port, such as 8087, and leave it closed to external traffic.

1. On the development machine, run `./gradlew :relayServer:distTar`. Transfer `relayServer/build/distributions/relayServer.tar` to the VPS. It runs on Java 21.
2. Extract the distribution and run its `bin/relayServer` under a dedicated service user. A systemd template is in `relayServer/deploy/own-it-relay.service`. Its `ExecStart` assumes the launcher is at `/opt/own-it-relay/bin/relayServer`. Install the template in `/etc/systemd/system` and start it with `sudo systemctl enable --now own-it-relay`.
3. Add a TLS virtual host. For Caddy, use the following site block and reload your existing configuration.

   ```caddyfile
   relay.example.com {
       reverse_proxy 127.0.0.1:8087 {
           header_up X-Real-IP {remote_host}
       }
   }
   ```

   For Nginx or another proxy, forward WebSocket upgrades, overwrite `X-Real-IP` with the connecting client's address, and set the upstream read timeout above the relay's 20-second heartbeat. Enable proxy-header trust only when the backend can be reached solely through that proxy. Keep credentials and payloads out of request logs.
4. Verify that `curl --fail https://relay.example.com/healthz` returns `ok`. Test with staging builds first. Set `OWN_IT_RELAY_URL=wss://relay.example.com` in the environment when building **both** desktop and mobile. GitHub release builds default to the own it relay. Set the repository Actions variable `OWN_IT_RELAY_URL` to override it. Local builds with an empty variable use Wi-Fi pairing only. A QR code carries the room and phone credential. The relay hostname comes from the build.
5. Enable **Allow sync through the internet** on the desktop pairing screen and scan the new QR code. Put the iPhone on cellular with Wi-Fi off. Save a test card on desktop, review it on the phone, then verify the updated schedule on desktop. The phone should show **Connected through relay**. Close and reopen both apps and repeat without scanning again.

Set an explicit resource budget for the one service process. Check aggregate service activity with `journalctl -u own-it-relay` and your proxy or server metrics. Each desktop can serve one active relay transfer at a time. After a service restart, open desktops reconnect automatically. For rollback, stop the relay or ship a build with the relay origin empty. Direct paired Wi-Fi remains available. To revoke relay access for previously paired phones on one desktop, choose **Reset relay pairing** and rescan to use the relay again.


## Data storage

The desktop app and the MCP server keep the wheel in `own-it.db`, in the data folder of the OS:

| OS | Folder |
|---|---|
| Windows | `%APPDATA%\own-it` |
| macOS | `~/Library/Application Support/own-it` |
| Linux | `$XDG_DATA_HOME/own-it`, or `~/.local/share/own-it` |

Set `OWN_IT_DATA_DIR` to use another folder. The phone apps keep their own database and merge it with the desktop's when they sync.

Versions before 1.0.2 used the name `again-and-again` for this folder, the database file, the MCP server entry and the environment variable. The first start of 1.0.2 copies the old wheel into the new folder and leaves the old folder untouched as a backup; the phone apps rename their database in place. In **Settings → Connect assistant apps**, an entry under the old name shows **needs update**, and **Update** replaces it.

## Architecture

```mermaid
flowchart LR
    A[Assistant app] -- MCP over stdio --> M[mcpServer]
    M --> C[core]
    D -. runs with the mcp flag .-> M
    D[desktopApp] --> U[ui]
    P[androidApp] --> U
    I[iosApp] --> U
    U --> C
    C --> DB[(SQLite wheel)]
    P <-- local sync over HTTPS --> D
    I <-- local sync over HTTPS --> D
```

| Module | What it holds |
|---|---|
| `core` | Everything that is not UI, in Kotlin Multiplatform for Android, iOS and the JVM: the card model, the review ladder, chapters, duplicate detection, the SQLDelight database and its migrations, the sync protocol and merge rules, the assistant tools with their descriptions, and the rules for adding the wheel to each assistant app's configuration. |
| `ui` | Every screen in Compose Multiplatform: the wheel, the review panel, chapters, the card editor, all cards, settings and pairing, with their view models and the theme. |
| `desktopApp` | The desktop entry point: opens the database, starts the local sync server and shows the shared `App`. Started with `--mcp`, it runs the MCP server instead, which is how connected assistant apps start it. |
| `androidApp` | The Android entry point, plus the Android-only parts: reminders with WorkManager, the QR scanner and the share target. |
| `iosApp` | A SwiftUI host for the shared `App`, as an Xcode project. |
| `mcpServer` | The MCP server, using the official Kotlin MCP SDK. It turns MCP calls into calls to `core`. The desktop app runs it with `--mcp`, and it also builds as a standalone start script for the MCP Inspector and manual setups. |

The logic and the screens live in `commonMain` of `core` and `ui`. Platform source sets hold only what differs per platform: the SQLite driver, the data folder, the time zone, the HTTPS sync server and its certificate on the JVM, the certificate-pinning HTTPS client (shared by the desktop and Android in `jvmAndAndroidMain`, and on Darwin for iOS), and the files and commands of the assistant connections. About 7,500 of the 9,100 non-blank lines of app Kotlin (82%) are in `commonMain`, and the MCP server and the apps share the same `core` code.

Main libraries: Kotlin 2.4.21, Compose Multiplatform 1.12.2, SQLDelight 2.4.1, Ktor 3.6.2 (HTTPS sync: Netty on the desktop, CIO on Android, Darwin on iOS), kotlinx.serialization, the Kotlin MCP SDK 0.16.0, WorkManager and ZXing on Android.

## Build and test

```bash
./gradlew check
```

This runs ktlint (Kotlin coding conventions), the unit tests of `core` on the JVM and Android, the Compose UI tests on the JVM, the MCP server tests, and Android lint. A fresh clone needs the Android SDK for this, because `check` includes the Android targets.

## Fonts

The shared UI bundles Caudex, Bricolage Grotesque, Caveat and Recursive (Latin subsets) in `ui/src/commonMain/composeResources/font`. They are licensed under the SIL Open Font License 1.1; the license texts are in `ui/src/commonMain/composeResources/files/licenses`.
