# CallSum

**Summaries of your phone calls, in any language, on your phone.**

CallSum takes the recordings your phone already makes and turns each call into a transcript in the
original language, a short summary, key points and action items. Speech recognition and
summarisation both come from a single request to Google's Gemini API.

[![CI](https://github.com/thehadiaman/Audio-summarizer/actions/workflows/ci.yml/badge.svg)](https://github.com/thehadiaman/Audio-summarizer/actions/workflows/ci.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Min SDK](https://img.shields.io/badge/minSdk-26-3DDC84?logo=android&logoColor=white)
![Gemini API](https://img.shields.io/badge/Gemini%20API-audio%20%2B%20JSON%20schema-8E75B2?logo=googlegemini&logoColor=white)

<p align="center">
  <img src="docs/screenshots/calls.png" width="23%" alt="Call list grouped by day, with live status" />
  <img src="docs/screenshots/summary.png" width="23%" alt="Summary with key points and action items" />
  <img src="docs/screenshots/transcript.png" width="23%" alt="Arabic and English transcript, with the line being played highlighted" />
  <img src="docs/screenshots/dark.png" width="23%" alt="Dark theme" />
</p>

## Why

A lot of calls don't happen in one language. In Dubai, a single call to a garage can switch between
Arabic and English several times, and a call home can mix Malayalam with English. Most
transcription tools expect one language per recording. CallSum asks Gemini to transcribe each
language in its own script and to write the summary in whatever language you read best.

Since Android 10, regular apps can't record phone calls. So CallSum doesn't try to. It works with
the recorder built into your phone, or with any audio file you share to it.

## Features

- **Any language, including mixed ones.** The transcript stays in the language and script that was
  spoken. The summary is written in a language you pick (15 languages, or "same as the call"). You
  can re-summarise any call in another language.
- **Structured summaries.** Each call gets a title, a 2–4 sentence overview, key points, action
  items (with owner and due date when someone states them), participants, the languages spoken,
  and the overall sentiment.
- **A transcript you can navigate.** Lines are labelled by speaker and timestamped. Tap a line and
  the audio jumps there; the line being played is highlighted. Each line's direction follows its
  dominant script, so Arabic reads right-to-left and mixed lines stay readable.
- **Several ways in.** *Share → CallSum* from a recorder app, WhatsApp or a file manager, *Open
  with*, a file picker, or **automatic import** from your recorder's folder every 15 minutes.
- **Formats Gemini can't read are converted.** AMR and 3GP recordings are converted to AAC/M4A on
  the phone using the platform `MediaCodec` APIs.
- **Names and times from file names.** Formats from Samsung (`Call recording Ahmed_261126_101530.m4a`),
  Xiaomi (`Ahmed(+9715…)_20261126101530.mp3`) and common date stamps are recognised.
- **Processing survives closing the app.** WorkManager waits for a network connection, retries
  rate limits and server errors with exponential backoff, and notifies you when a summary is ready
  or has failed.
- **Search across everything.** Contact names, summaries and full transcripts, in any script.
- **Built with privacy in mind.** The API key is encrypted with an Android Keystore AES-GCM key.
  Backups are disabled. Uploaded audio is deleted from Google's servers as soon as the summary is
  saved. Recordings are de-duplicated by SHA-256, so the same file is never stored twice.

## How it works

```mermaid
flowchart LR
    R["Phone's call recorder"] -->|"share / folder scan"| I["CallImporter<br/>copy · SHA-256 dedupe<br/>AMR → M4A"]
    I --> DB[("Room")]
    I --> W["SummarizeCallWorker<br/>(WorkManager)"]
    W -->|"1 · resumable upload"| F["Gemini Files API"]
    W -->|"2 · generateContent<br/>audio + JSON schema"| G["Gemini model"]
    G -->|"transcript + summary"| W
    W -->|"3 · delete upload"| F
    W --> DB
    W --> N["Notification"]
    DB -->|"Flow"| UI["Compose UI"]
```

1. The recording is copied into private app storage. Content URIs shared by other apps are only
   readable for a short time.
2. The worker uploads the audio with the Files API's resumable protocol, then waits until Gemini
   reports the file as `ACTIVE`.
3. A single `generateContent` call sends the audio, a system prompt and a **JSON Schema**
   (`responseJsonSchema`). The schema puts the transcript before the summary on purpose: the model
   writes the summary after it has "heard" the whole call, which keeps the summary closer to what
   was said.
4. The result is validated and saved to Room, the UI updates through `Flow`, and the uploaded copy
   is deleted from Gemini.

If an attempt fails after the upload, the next retry reuses the uploaded file (uploads expire after
48 hours) instead of sending the audio again. Errors are typed: a bad API key or a blocked request
fails immediately with a clear message, while rate limits and 5xx errors retry automatically.

## Architecture

A single module with clear layers, wired together with Hilt:

| Package | Responsibility |
| --- | --- |
| `domain.model` | Plain Kotlin models: `CallRecording`, `CallSummary`, `AppSettings` |
| `data.local` | Room database (calls, summaries, seen sources), DAO, JSON type converters |
| `data.remote` | Gemini REST client (OkHttp + kotlinx.serialization), prompt and schema, response parsing |
| `data.importer` | Importing, AMR/3GP conversion, recorder file-name parsing, folder scanning |
| `data.settings` | DataStore settings and Keystore-encrypted API key |
| `data.repository` | `CallRepository`, the single source of truth for calls |
| `work` | Summarisation pipeline, WorkManager workers, queue and folder watcher |
| `ui` | Compose screens, ViewModels (`StateFlow`), type-safe navigation, theme |

**Stack:** Kotlin 2.4 · AGP 9.5 · Jetpack Compose (BOM 2026.11, Material 3) · Hilt · Room ·
WorkManager · DataStore · OkHttp 5 · kotlinx.serialization · Media3 ExoPlayer · Navigation Compose
(type-safe routes) · Gradle version catalog.

## Getting started

**You need:** JDK 17 and the Android SDK (or Android Studio), and a phone running Android 8.0 or later.

1. **Get a Gemini API key** at [aistudio.google.com/apikey](https://aistudio.google.com/apikey).
   A Gemini app subscription (such as Google AI Pro) doesn't include API access; API keys are
   separate and have a free tier.
2. **Build and install:**
   ```bash
   ./gradlew installDebug          # debug build on a connected phone
   ./gradlew assembleRelease       # R8-shrunk APK in app/build/outputs/apk/release/
   ```
   Every CI run also attaches a ready-to-install release APK.
3. **Open Settings in the app**, paste your key and tap *Save*. The app checks the key right away.
   The default model is `gemini-3.8-flash`. You can pick another model or type any Gemini model ID.
4. **Get calls into CallSum:**

   | Phone | What to do |
   | --- | --- |
   | Samsung | Turn on call recording in the Phone app, then link the `Recordings/Call` folder in CallSum's Settings |
   | Xiaomi / Redmi / POCO | Link `MIUI/sound_recorder/call_rec` |
   | Any other recorder | Share a recording to CallSum, or link the folder the recorder saves to |

   Whether call recording is available depends on your phone model and region. When you link a
   folder, recordings more than a day older than the link are imported but not summarised, so a
   folder full of old calls doesn't use up your API quota. Summarise those one at a time.

### Try it without an API key

Debug builds include a demo-data receiver that only adb can trigger. It fills the app with sample
calls (Arabic/English, Malayalam/English and English) in every state:

```bash
adb shell am broadcast -n com.hadiaman.callsum/.debug.DemoDataReceiver --ez placeholder_key true
```

## Testing

```bash
./gradlew testDebugUnitTest lintDebug
```

The 40 JVM tests cover:

- the Gemini protocol, tested against MockWebServer: resumable upload headers, the API key sent
  only in a header, polling for processing, and error mapping
- response parsing: schema-shaped JSON, code-fenced output, truncated and blocked answers
- the summarisation pipeline end to end: status changes, reusing and re-uploading files, and
  deleting the uploaded copy
- recorder file-name parsing, text direction for mixed scripts, formatters and converters

The app was also tested on an Android 17 emulator: importing from a linked folder, converting a
3GP recording, the real Gemini endpoints rejecting an invalid key, tap-to-seek, and the dark
theme.

[GitHub Actions](.github/workflows/ci.yml) runs the tests, Android lint and an R8 release build on
every push, and uploads the APK and reports.

## Privacy and consent

- Recordings, transcripts and summaries stay on the phone. App backups and device-to-device
  transfer are turned off.
- Summarising sends the audio to Google's Gemini API, and CallSum deletes it from Google's servers
  as soon as the summary is saved. On the API's free tier, Google may use submitted content to
  improve its products. Use a paid key if that matters to you.
- **Get consent before you record anyone.** Laws on call recording differ by country. In the UAE,
  for example, recording a private conversation without consent can be a criminal offence. CallSum
  is a personal tool for calls you're allowed to record.

## Project layout

```
app/src/main/java/com/hadiaman/callsum/
├── data/          importer · local (Room) · remote (Gemini) · repository · settings
├── di/            Hilt modules
├── domain/model/  plain Kotlin models
├── notifications/ summary-ready / failed notifications
├── ui/            calls · detail · settings · components · navigation · theme
└── work/          CallSummarizer, workers, queue, folder watcher
app/src/debug/     demo-data receiver (debug builds only)
app/src/test/      unit tests and fakes
```

## Ideas for later

- Match speaker labels to names in Contacts
- Turn action items into calendar events or tasks
- A home-screen widget showing today's action items

---

Built by Hadi Aman.
