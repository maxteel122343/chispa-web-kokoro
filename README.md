# Chispa (Android)

Chispa is a voice-first AI language tutor rebuilt as a native Android application using **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, and **DataStore**.

## Features

- **Onboarding**: Choose from 20 isolated target languages (default `en-GB`), native language for tips, starting CEFR level (`A1`–`C2`), and roast intensity (`Playful`, `Spicy`, `Surgical`).
- **Voice Home (`Speak`)**: Animated mascot aura reactive to microphone audio, native `SpeechRecognizer` + `AudioRecord` RMS barge-in monitor for hands-free **Modo Conversa** (auto-submit on silence, proactive silence nudges, interrupt), inline **Type** fallback, roleplay & grammar voice continuation banners, and structured `[CORREÇÃO]` / `[ROAST]` / `[DESAFIO]` feedback cards.
- **Chat**: Persistent per-language threads with structured tutor replies, read-aloud playback, and one-tap save to flashcards.
- **Games**: *Error Detective*, *Sentence Order*, and *Vocabulary Pairs* across `Livre`, `Revisar`, and `Preparar` modes with a 45 XP/day UTC cap and session history.
- **Study Plan**: CEFR unit lessons (+25 XP each), 12-question CEFR placement test that updates your level and rebuilds the plan, and 50 everyday roleplay situations across 5 categories.
- **Reader**: Import audio and text-based PDFs, read in paged or continuous mode, translate in parts with optional four-mode Chromocode word-order coloring, and optionally navigate by eye gaze, winks, asymmetric brows/smiles, or unilateral cheek lift with adjustable sensitivity.
- **Flashcards (SM-2)**: Spaced-repetition review queue with interval previews (`Again`/`Hard`/`Good`/`Easy`), pronunciation playback, pause/resume/delete deck controls, manual add, and batch card generation.
- **Grammar & Phrasebook**: 5 interactive grammar topics (multiple choice + fill-in-the-blank) with voice continuation into Chispa, plus a searchable per-language phrasebook.
- **Progress**: Streak, total XP, daily games XP (UTC), situations practiced, skills breakdown, global recurring errors, and recent activity feed.
- **Settings & Optional Cloud Sync**: Isolated language progress switcher, native language, roast intensity, auto-speak toggle, **Kokoro-FastAPI** vs **Voz do sistema (Offline)** TTS selector with voice catalog refresh, global tutor memories, and optional Supabase authentication & REST sync.

## Architecture & Persistence

- **UI**: Jetpack Compose + Material 3 with adaptive `NavigationBar` (Compact) and `NavigationRail` (Medium/Expanded).
- **Typography**: Local bundled Google Fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`).
- **Local Storage**: Room (`ChispaDatabase`) for isolated per-language data and global memories; DataStore (`PreferencesStore`) for preferences and optional Supabase session tokens.
- **Reader facial tracking**: MediaPipe Face Landmarker uses iris landmarks and facial blendshapes locally. Camera frames are processed in memory and are not saved or uploaded; tracking remains opt-in. The model exposes cheek lift, not directional single-cheek puff.

## Optional Configuration (AI Studio Secrets)

Configure any of these keys in the **Secrets panel in AI Studio** (mapped via `.env` / `.env.example` into `BuildConfig`). When unset, the app runs fully offline with sample coaching feedback, sample flashcards, and on-device system TTS:

- `QWEN_API_KEY` — Live Qwen tutoring replies & flashcard generation
- `KOKORO_FASTAPI_TTS_ENDPOINT` / `CHISPA_TTS_URL` — Kokoro-FastAPI speech endpoint
- `KOKORO_TTS_API_KEY` — Optional bearer token for Kokoro-FastAPI
- `KOKORO_TTS_MODEL` — Kokoro model name (defaults to `kokoro`)
- `SUPABASE_URL` / `VITE_SUPABASE_URL` — Optional Supabase project URL
- `SUPABASE_ANON_KEY` / `VITE_SUPABASE_ANON_KEY` — Optional Supabase anon key

> **Security note:** Values placed into `BuildConfig` are embedded in prototype APK builds and can be inspected if extracted. Use a backend proxy before shipping production APKs with sensitive third-party API keys.
