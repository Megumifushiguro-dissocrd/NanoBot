# 🌑 Nano Bot

**Your bots. Your device. No cloud.**

Nano Bot is a fully local-first AI agent app for Android. Every chat, bot, API
key, group and setting lives **on your phone** — there is no NanoBot server,
no database in the cloud, no telemetry. Outbound connections (AI providers,
GitHub, Gmail) happen directly between your device and the service you choose,
using keys **you** supply.

Theme: black + blue = dark blue. Includes a **Dynamic Island** style overlay.

---

## ✨ Features

### Onboarding (all on-device)
- **Sign up** with email + password + username, or **sign in with Google**
- **No OTP, no email server** — the account is created instantly on-device
  and you go straight to the next step
- Name your **organization** (e.g. `Neo`)
- After setup, **Nano** — your personal agent — sends you the first DM:
  *"Hi! I am your personal agent…"*

### Bots
- **`+` button (bottom right)** → add a bot: **image, name, description**,
  personality/system prompt, permissions
- Per-bot permissions: **Terminal** (run shell commands), **Network**,
  **Talk to other bots**
- Every bot gets **its own API key**; if a bot has no key, it falls back to
  the vault's default key — and **two bots can share one key**
- **Bot templates**: one-tap personalities (Coder, Shell Ops, Research Scout,
  Writing Coach, Study Buddy, Group Moderator, GitHub & Gmail, Data Analyst)
- **Duplicate** any bot with the same prompt, permissions, model and key
- Provider catalog with **auto-detection**: built-in OpenAI / OpenRouter /
  Groq / DeepSeek / Mistral / xAI / Gemini / local llama.cpp & Ollama entries
  + a scanner that finds **GGUF model files on your device**

### BYOK key vault (v1.2)
- **13 provider presets** — selecting one fills the endpoint and default
  model; pasting a key auto-detects OpenAI, OpenRouter, Groq, Gemini, xAI and
  more by prefix
- **Test key** button pings the real provider (`GET /models`, or a 1-token
  chat probe when needed) with saved status, message and latency
- **Default key** for bots without their own slot; deleting a key cleans up
  bot references automatically
- **Usage & costs dashboard**: every call logged locally with real token
  counts from the provider, latency, success rate, per-key and per-bot
  roll-ups, and estimated USD cost per model (local models = $0)
- **Backup & restore**: export bots, keys, groups, chats and settings to a
  single JSON file via the system file picker, import on any device

### Chats & groups
- DMs with bots, all stored locally in Room
- **Markdown replies**: fenced code blocks, headings, lists, bold, italic and
  inline code rendered in the dark-blue theme
- **Typing indicator** while a bot is working, **in-chat search**, **search
  bots & chats** on Home, **long-press a message** to delete it, **clear
  chat**, and tap a DM title to edit the bot
- **Groups**: create one, invite your **bots**, and add **other Nano Bot users
  by username** (on-device directory)
- Give bots **permissions** on how to work (terminal / network / bot talk)
- Bots are trained to use the **terminal**: a bot can emit `[[RUN:command]]`
  and the engine executes it on-device, feeds the output back and lets the
  bot continue (up to 2 tool rounds). For `pkg` / `npm` installs the app can
  hand the command to **Termux** (the non-root way).
- **Bots talk to each other**: in a group, mention with **`@BotName`** or
  **`@everyone`**; a bot's reply can @mention another bot, which then answers
  (chain depth limited to 2 to prevent loops)

### Notifications & Dynamic Island
- **Task-done notifications** fire even when the app is closed, in the
  background, or the phone is asleep (foreground agent service)
- **Dynamic Island** toggle in Settings, with two modes:
  | Mode | Behaviour |
  |---|---|
  | **Alert only** | When a bot needs an answer, the pill shows *"{bot} wants to ask you"* **instead of** a notification |
  | **All times** | The pill **always shows the clock**; when a bot needs an answer the phone **buzzes**, the clock **goes away** and the pill shows *"{bot} wants to ask you"*; task-done also flashes the pill + notifies |
- Bot protocol: a bot writes `[[ASK_USER]]your question?` whenever it needs an
  answer — the engine routes it to the island or notification per the mode
- Tapping the pill opens the right chat instantly

### Connections
- **GitHub**: paste a personal access token → verified live against
  `api.github.com` from your device → bots with Network permission can see the
  connected account
- **Gmail**: token/label stored locally for direct-from-device use (real OAuth
  flow instructions below)

---

## 🏗 Architecture

```
app/src/main/java/com/nanobot/
├── NanoBotApp.kt / AppContainer.kt   # manual DI container, onboarding orchestration
├── MainActivity.kt                   # single activity, notification deep-links
├── data/                             # Room v2: users, bots, messages, groups,
│   ├── Entities.kt / Daos.kt         # conversations, api_keys, providers,
│   │                                 # settings, usage_records (+ 1→2 migration)
│   └── repo/                         # Auth, Bot, Chat, Group, KeyVault, Usage,
│                                     # Backup, Settings, Provider repositories
├── ai/
│   ├── Llm.kt                        # OpenAI-compatible + Gemini providers
│   │                                 # with retries + token accounting
│   ├── KeyTester.kt                  # real provider key test (/models)
│   ├── ProviderPresets.kt            # 13 BYOK provider presets
│   ├── UsagePricing.kt               # estimated $ per model
│   ├── BotTemplates.kt               # one-tap bot personalities
│   └── ModelScanner.kt               # on-device GGUF auto-detection
├── core/
│   ├── util/Security.kt              # PBKDF2 hashing, 8-digit codes
│   ├── terminal/CommandRunner.kt     # sh execution + Termux bridge
│   └── notification/Notifier.kt      # channels, task-done, bot-question
├── island/
│   ├── IslandManager.kt              # island routing rules (modes)
│   └── IslandService.kt              # overlay foreground service (pill window)
├── service/
│   ├── AgentService.kt               # keeps tasks alive in background
│   ├── AgentEngine.kt                # the brain: turns, tool calls, groups,
│   │                                 # @mentions, bot-to-bot chains, usage log
│   └── AgentMarkers.kt               # [[RUN:]] / [[ASK_USER]] / @mention parser
└── ui/
    ├── theme/                        # black + dark blue tokens & shaders
    ├── island/IslandPill.kt          # the pill (clock, pulse, question card)
    ├── markdown/                     # dependency-free markdown parser + view
    └── screens/                      # auth, home, chat, bots, groups,
                                      # settings, keys, providers, terminal,
                                      # connections, usage, backup
```

- **Stack**: Kotlin, Jetpack Compose (Material 3), Room, OkHttp, Coil,
  Navigation-Compose. No backend, no DI framework, no analytics.
- **Auth**: passwords salted + PBKDF2-hashed (60k iterations) on-device.
- **Min SDK 26** (Android 8.0), target/compile SDK 34+.

## 📲 Install & test (easiest way — no computer needed)

Every push to `main` builds the app automatically on GitHub:

1. Open the repo on GitHub → **Actions** tab → latest "Build Nano Bot" run
2. Scroll down to **Artifacts** → download `nanobot-debug-apks`
3. Inside you'll find `app-arm64-v8a-debug.apk` (most modern phones),
   `app-x86_64-debug.apk` (emulators), `app-armeabi-v7a-debug.apk` (old
   32-bit), `app-universal-debug.apk` (everything)
4. Copy an APK to your phone, tap it, allow "install unknown apps" — done.

Tag a version (`v1.0.0`) and the **Release** workflow attaches all APKs to a
GitHub Release automatically.

## 🔨 Building locally

You need **Android Studio** (or JDK 17 + Android SDK):

```bash
# debug APKs per ABI (arm64-v8a, armeabi-v7a, x86_64) + universal
./gradlew assembleDebug

# release (minified)
./gradlew assembleRelease
```

Output: `app/build/outputs/apk/debug/app-arm64-v8a-debug.apk`,
`app-armeabi-v7a-debug.apk`, `app-x86_64-debug.apk` and
`app-universal-debug.apk` (splits are configured in `app/build.gradle.kts`).

Or just open the folder in Android Studio and press **Run** on a device /
emulator (x86_64 emulators work with the x86_64 split).

## 🖼 Logo & animations

- Brand logo: **`img/logo.png`** (source of truth) → used as the **launcher
  icon** at every density (legacy square + round, adaptive foreground, themed
  monochrome) and bundled as `app/src/main/assets/logo.png` for the auth
  screens with a scale-in + floating animation. Replace both files (same
  filenames) to rebrand — see `img/README.md`.
- Animations: breathing dark-blue gradient background on the auth screens,
  pulsing glow line under the wordmark, floating logo, animated Dynamic
  Island pill (pulse + content-size springs).

## 🔑 Honest notes (cloud-free by design)

1. **No OTP / email codes** — real email verification needs a mail server and
   Nano Bot is cloud-free, so the code step was removed entirely: signup goes
   straight into the app. Want email codes later? Add an SMTP library and an
   email step between signup and the org screen — nothing else changes.
2. **Google sign-in** — the built-in flow creates a local Google-style
   account on-device. For real Google OAuth: add the Credential Manager
   library + your OAuth client ID, and swap `AuthRepository.loginWithGoogle`
   for the Google ID token flow (your verified email then drives the account).
3. **Gmail API** — needs a Google Cloud OAuth client; the app stores the token
   you paste and uses it directly from the device.
4. **Terminal without root** — commands run as the app's own user. `pkg`/`npm`
   installs go through **Termux** (install Termux + Termux:API, grant
   `RUN_COMMAND`). This is the supported, safe path.
5. **Local GGUF models** — the scanner lists model files it can legally see
   (shared storage / public dirs / app dirs). To actually run inference, point
   a provider at a local OpenAI-compatible server (llama.cpp `-–server`,
   Ollama, LM Studio) at `http://127.0.0.1:8080/v1` etc.

## 🤖 Bot protocol cheatsheet

| Marker | Meaning |
|---|---|
| `[[ASK_USER]]question?` | Bot needs an answer → Dynamic Island / notification |
| `[[RUN:command]]` | Bot runs a shell command on-device (terminal permission) |
| `@BotName` | Mention a bot in a group |
| `@everyone` | Reach every bot in the group |

## 📱 Permissions used

| Permission | Why |
|---|---|
| `INTERNET` | Talk to your AI providers / GitHub / Gmail directly |
| `POST_NOTIFICATIONS` | Task-done + bot-question alerts (background/sleep) |
| `SYSTEM_ALERT_WINDOW` | The Dynamic Island overlay pill |
| `FOREGROUND_SERVICE(_SPECIAL_USE)` | Agent task runner + island service |
| `VIBRATE` | Buzz when a bot needs an answer (All-times mode) |
| `READ_EXTERNAL_STORAGE` (≤32) | Optional GGUF auto-detection |

---

**Nano Bot 1.2** — built to run entirely on your device. MIT licensed.