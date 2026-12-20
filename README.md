# Chispa (Android + Web PWA)

Native Kotlin / Jetpack Compose language tutor paired with a companion Next.js PWA in `/web`, sharing the same **Qwen** prompt contract (`[CORREÇÃO]`, `[ROAST]`, `[DESAFIO]`) and **Supabase** backend schema.

## Highlights

- **Voice-First Coaching + Modo Conversa Contínua**: Animated Chispa mascot with **Hold to Speak** mode and an optional **Modo Conversa** toggle (persisted in DataStore). Kokoro-FastAPI is the default voice; failures are reported without automatically switching voices. Android TTS remains available as a manual offline choice, and barge-in interruption is supported.
- **Games (Offline-First + 45 XP Daily Cap)**: Play **Error Detective**, **Sentence Order**, and **Vocabulary Pairs** with instant feedback, TTS playback, session history, and XP sync.
- **Grammar Practice + Phrasebook**: Interactive grammar library with 5-question quizzes (3 MCQ + 2 fill-in-the-blank), **Continuar em voz com Chispa** context handoff, and a personal searchable phrasebook.
- **50 Everyday Situations + Progress Dashboard**: Enhanced situations list with category counts, practiced badges, and role-play history; plus a dedicated **Progress** dashboard showing streak, daily/total XP, skills bars, recurring errors, and recent activity.
- **20 Target Languages (Isolated Progress)**: Canonical default `en-GB` (with `en-US` and 18 other languages). Each language tracks isolated study plans, lessons, flashcards, conversations, games, grammar, phrasebook, situations, XP, and streaks.
- **Offline-First + Supabase Auth & Sync**: Room v2 (with safe `MIGRATION_1_2`) + DataStore remain the local source of truth. When signed in with Supabase Auth (email + password) in **Settings → Conta e Sincronização**, all 7 tables sync bidirectionally without breaking offline mode.
- **Structured Tutor Feedback**: Every turn returns **Correction**, **Roast**, and **Next Challenge** tuned to CEFR level (`A1`–`C2`) and Roast Intensity (`Playful`, `Spicy`, `Surgical`), plus optional active roleplay or grammar voice context.
- **Progressive Tutor Replies**: Qwen streams short responses to Android and web; clients show partial text and start Kokoro speech section by section. Voice barge-in cancels active generation and queued playback; continuous Android mode resumes listening after speech completes.
- **Companion Web PWA (`/web`)**: Next.js 15 App Router PWA sharing the same Supabase tables and Qwen response format, featuring login/sign-up, text/voice chat (server-side `/api/chat` + Web Speech API), **Jogos** (all 3 games + daily XP cap), expanded **Progresso** dashboard, and memories management.

## Secrets & Backend Setup

### 1. Supabase database schema
Run `supabase/schema.sql` in your Supabase project's **SQL Editor** to create all 7 tables with **Row Level Security (RLS)** enabled (`auth.uid() = user_id`): `tutor_memories`, `language_progress`, `game_sessions`, `grammar_topics`, `grammar_practice_sessions`, `phrasebook_entries`, and `situation_history`.

### 2. Android configuration
For local builds, configure these values through the **Secrets panel in AI Studio**:
- `QWEN_API_KEY`: Bearer token for `https://api.uncensoredllm.ai/v1/chat/completions` (`qwen4-35b-a3b-uncensored`). If omitted, Chispa automatically falls back to `LocalPlaceholderTutorAiRepository`.
- `SUPABASE_URL`: Your Supabase project URL (`https://<ref>.supabase.co`).
- `SUPABASE_ANON_KEY`: Your Supabase **public anon key** (never use `service_role` in Android or web clients).
- `CHISPA_TTS_URL`: Public URL for the companion web `/api/tts` endpoint (for example, `https://your-chispa-app.example/api/tts`). If omitted or unavailable, Android reports the Kokoro-FastAPI error; select **Voz do sistema** in Settings to use native TextToSpeech.

The Codemagic release build reads `QWEN_API_KEY` and `CHISPA_TTS_URL` from its
`chispa_android_test` environment group. Qwen's key is compiled into this app's
`BuildConfig`, so it is extractable from the APK; only use a restricted test key
and do not distribute the APK. Kokoro's provider key stays server-side.
Placeholder defaults live in `.env.example`.

## Running the Web Version (`/web`)

```bash
cd web
cp .env.example .env.local
# Fill in server-only QWEN_API_KEY, KOKORO_FASTAPI_TTS_ENDPOINT, NEXT_PUBLIC_SUPABASE_URL,
# and NEXT_PUBLIC_SUPABASE_ANON_KEY
npm install
npm run dev
```

On the web app, `QWEN_API_KEY` stays strictly server-side inside `/web/src/app/api/chat/route.ts`. When omitted, the web app also falls back to offline example responses.

### Building an Android release APK with Codemagic

The root `codemagic.yaml` defines a manual-only release APK build. To set it up:

1. Add this repository to Codemagic and scan the branch containing `codemagic.yaml`.
2. Create a test Android keystore locally, keep a secure backup, then upload it in
   **Team settings → codemagic.yaml settings → Code signing identities → Android
   keystores** with the reference name `chispa_test_release`. Codemagic does not
   let you download an uploaded keystore later; keep your own backup and reuse the
   same keystore for updates to this APK.

   For example:

   ```sh
   keytool -genkey -v -keystore chispa-test.keystore -storetype JKS -keyalg RSA -keysize 2048 -validity 10000 -alias chispa_test
   ```

   Save the passwords you choose; Codemagic needs the keystore password, alias,
   and key password when you upload it.
3. Add an environment variable group named `chispa_android_test` with
   `QWEN_API_KEY` (secret) and `CHISPA_TTS_URL` (the public URL of the deployed
   Chispa `/api/tts` route). Do not use the Kokoro provider key here; that key
   remains server-side.
4. In Codemagic, start **Chispa Android release APK** manually on the test branch
   and download the generated APK from build artifacts.

The `linux_x2` build machine requires Codemagic billing to be enabled. Builds are
manual; this workflow does not deploy to Vercel or publish to Google Play.

A server-side Qwen proxy is required before distributing the APK. Uninstall a
previously installed APK if its signing key differs.

### 3. Kokoro-FastAPI TTS

The web `/api/tts` route proxies requests to the OpenAI-compatible Kokoro-FastAPI endpoint and returns generated audio. The app defaults to **Kokoro-FastAPI** on Android and web. If it is unavailable, the app displays an error; it does not switch voices automatically. Users can select **Voz do sistema** to use Android TextToSpeech or the browser Web Speech API, including offline where the platform voice is installed.

- The Kokoro voice selector loads the server's available voices through `GET /api/tts`; the route proxies `/v1/audio/voices` and keeps the API key server-side. The catalog is dynamic: the base model lists 54 voices, while the current Space returned 72 installed voice entries across English, Spanish, French, Hindi, Italian, Japanese, Chinese, and Brazilian Portuguese.
- Android saves the selected voice per target language in DataStore; web saves it per target language in browser preferences. All available voices remain selectable regardless of the current target language.
- The recommended Portuguese voice is `pf_dora`. Kokoro's Portuguese voices are Brazilian, so `pt-PT` also uses Brazilian pronunciation by default. Languages without a native Kokoro voice have no automatic English-voice default; choose a voice manually or select **Voz do sistema**.
- Set the server-only `KOKORO_FASTAPI_TTS_ENDPOINT` to the FastAPI `/v1/audio/speech` URL. For the Hugging Face Space used by this project, the URL is `https://seeker-zone-70-lindu.hf.space/v1/audio/speech`.
- `KOKORO_TTS_ENDPOINT` and `KOKORO_TTS_URL` remain supported as compatibility aliases when `KOKORO_FASTAPI_TTS_ENDPOINT` is empty.
- Set `KOKORO_TTS_MODEL` to the model name expected by the server (`kokoro` by default).
- Set `KOKORO_TTS_API_KEY` as a server-side secret when the Space requires authentication. Do not put this key in Android or browser configuration.
- Set Android `CHISPA_TTS_URL` to the deployed web `/api/tts` URL. Android downloads generated audio and plays it with `MediaPlayer`; no model is bundled in the APK.
- Previous saved `KOKORO` preferences migrate to **Kokoro-FastAPI**. The system voice remains a separate, manual option.
- The Hugging Face CPU Space may sleep when idle, so the first request can have a cold-start delay. Use a continuously available instance if the product requires predictable low latency.

For local development, run Kokoro-FastAPI on port 8880 and point `KOKORO_FASTAPI_TTS_ENDPOINT` to its `/v1/audio/speech` route. Kokoro-82M is Apache 2.0 licensed; the container image and model are not copied into the Android APK. Continuous voice submits after 1.2 seconds of silence; Android reopens the microphone about 180 ms after the final spoken section.

## Tech Stack

- **Android**: Kotlin, Jetpack Compose (Material 3), AGP `9.1.1`, KSP `2.3.6`, Secrets Gradle Plugin `2.0.1`, Room `2.7.1`, DataStore `1.1.4`, Navigation Compose, Ktor `3.2.2`, Supabase Kotlin `3.2.0` (`auth-kt` + `postgrest-kt`)
- **Web (`/web`)**: Next.js `15`, React `19`, TypeScript, Tailwind CSS `4`, `@supabase/supabase-js`, Web Speech API, PWA manifest + service worker
- **Database**: Shared RLS-protected Supabase schema in `supabase/schema.sql`
