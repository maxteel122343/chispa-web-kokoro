# Chispa (Android + Web PWA)

Native Kotlin / Jetpack Compose language tutor paired with a companion Next.js PWA in `/web`, sharing the same **Qwen** prompt contract (`[CORREÇÃO]`, `[ROAST]`, `[DESAFIO]`) and **Supabase** backend schema.

## Highlights

- **Voice-First Coaching + Modo Conversa Contínua**: Animated Chispa mascot with **Hold to Speak** mode and an optional **Modo Conversa** toggle (persisted in DataStore). Chispa prefers Kokoro-82M audio, falls back to Android TTS offline, and supports instant barge-in interruption. When continuous mode is enabled, the mic reopens after playback ends.
- **Games (Offline-First + 45 XP Daily Cap)**: Play **Error Detective**, **Sentence Order**, and **Vocabulary Pairs** with instant feedback, TTS playback, session history, and XP sync.
- **Grammar Practice + Phrasebook**: Interactive grammar library with 5-question quizzes (3 MCQ + 2 fill-in-the-blank), **Continuar em voz com Chispa** context handoff, and a personal searchable phrasebook.
- **50 Everyday Situations + Progress Dashboard**: Enhanced situations list with category counts, practiced badges, and role-play history; plus a dedicated **Progress** dashboard showing streak, daily/total XP, skills bars, recurring errors, and recent activity.
- **20 Target Languages (Isolated Progress)**: Canonical default `en-GB` (with `en-US` and 18 other languages). Each language tracks isolated study plans, lessons, flashcards, conversations, games, grammar, phrasebook, situations, XP, and streaks.
- **Offline-First + Supabase Auth & Sync**: Room v2 (with safe `MIGRATION_1_2`) + DataStore remain the local source of truth. When signed in with Supabase Auth (email + password) in **Settings → Conta e Sincronização**, all 7 tables sync bidirectionally without breaking offline mode.
- **Structured Tutor Feedback**: Every turn returns **Correction**, **Roast**, and **Next Challenge** tuned to CEFR level (`A1`–`C2`) and Roast Intensity (`Playful`, `Spicy`, `Surgical`), plus optional active roleplay or grammar voice context.
- **Companion Web PWA (`/web`)**: Next.js 15 App Router PWA sharing the same Supabase tables and Qwen response format, featuring login/sign-up, text/voice chat (server-side `/api/chat` + Web Speech API), **Jogos** (all 3 games + daily XP cap), expanded **Progresso** dashboard, and memories management.

## Secrets & Backend Setup

### 1. Supabase database schema
Run `supabase/schema.sql` in your Supabase project's **SQL Editor** to create all 7 tables with **Row Level Security (RLS)** enabled (`auth.uid() = user_id`): `tutor_memories`, `language_progress`, `game_sessions`, `grammar_topics`, `grammar_practice_sessions`, `phrasebook_entries`, and `situation_history`.

### 2. Android secrets (AI Studio Secrets panel)
Open the **Secrets panel in AI Studio** and configure:
- `QWEN_API_KEY`: Bearer token for `https://api.uncensoredllm.ai/v1/chat/completions` (`qwen4-35b-a3b-uncensored`). If omitted, Chispa automatically falls back to `LocalPlaceholderTutorAiRepository`.
- `SUPABASE_URL`: Your Supabase project URL (`https://<ref>.supabase.co`).
- `SUPABASE_ANON_KEY`: Your Supabase **public anon key** (never use `service_role` in Android or web clients).
- `CHISPA_TTS_URL`: Public URL for the companion web `/api/tts` endpoint (for example, `https://your-chispa-app.example/api/tts`). If omitted or unavailable, Android automatically uses the native TextToSpeech engine.

Secrets are injected into `.env` and exposed via `BuildConfig` using the Secrets Gradle Plugin. Placeholder defaults live in `.env.example`.

## Running the Web Version (`/web`)

```bash
cd web
cp .env.example .env.local
# Fill in server-only QWEN_API_KEY, KOKORO_TTS_ENDPOINT, NEXT_PUBLIC_SUPABASE_URL,
# and NEXT_PUBLIC_SUPABASE_ANON_KEY
npm install
npm run dev
```

On the web app, `QWEN_API_KEY` stays strictly server-side inside `/web/src/app/api/chat/route.ts`. When omitted, the web app also falls back to offline example responses.

### 3. Kokoro-82M TTS

The web `/api/tts` route is a server-side bridge to a Kokoro-82M OpenAI-compatible audio endpoint. It accepts `{ "text": "...", "voice": "af_heart", "language": "en-US" }` and returns `audio/mpeg`.

- Set `KOKORO_TTS_ENDPOINT` to your Kokoro audio endpoint, normally `http://localhost:8880/v1/audio/speech`.
- Set `KOKORO_TTS_MODEL` to the model name expected by your server (`kokoro` by default).
- Set `KOKORO_TTS_API_KEY` only if your Kokoro server requires authentication.
- For Android, set `CHISPA_TTS_URL` to the deployed web `/api/tts` URL. The Android app downloads the generated audio and plays it with `MediaPlayer`; no model is bundled in the APK.
- The Android Settings screen defaults to **Voz Kokoro** and can switch to **Voz do sistema**. If the endpoint is offline or fails, Android TTS is used.
- The web version uses `/api/tts` first and falls back to the browser Web Speech API.

For local development, run a Kokoro-82M-compatible container on port 8880 and keep `KOKORO_TTS_ENDPOINT` pointed to its `/v1/audio/speech` route. Kokoro-82M is Apache 2.0 licensed, but the container image and its runtime dependencies are not copied into the Android APK.

## Tech Stack

- **Android**: Kotlin, Jetpack Compose (Material 3), AGP `9.1.1`, KSP `2.3.6`, Secrets Gradle Plugin `2.0.1`, Room `2.7.1`, DataStore `1.1.4`, Navigation Compose, Ktor `3.2.2`, Supabase Kotlin `3.2.0` (`auth-kt` + `postgrest-kt`)
- **Web (`/web`)**: Next.js `15`, React `19`, TypeScript, Tailwind CSS `4`, `@supabase/supabase-js`, Web Speech API, PWA manifest + service worker
- **Database**: Shared RLS-protected Supabase schema in `supabase/schema.sql`
