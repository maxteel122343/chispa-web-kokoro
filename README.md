# Chispa (React + Express)

Voice-first AI language tutor rewritten from the Android Jetpack Compose app into a React 19, Vite, Tailwind CSS v4, and Express full-stack web application.

## Ported Features

- **Onboarding & 20 Isolated Target Languages**: Canonical default `en-GB` (`en-US` and 18 other languages). Every language isolates its study plan, lessons, flashcards, conversations, games, grammar drills, phrasebook, roleplay history, XP, and streak.
- **Voice-First Coaching (`Speak`)**: Animated Chispa mascot aura, Web Speech API recognition with **Tap to Speak** and persistent **Modo Conversa** toggle, keyboard **Type** fallback, barge-in interruption, and structured `[CORREÇÃO]`, `[ROAST]`, `[DESAFIO]` feedback tuned to CEFR level (`A1`–`C2`) and Roast Intensity (`Playful`, `Spicy`, `Surgical`).
- **Chat (`Chat`)**: Multi-conversation history per language, structured Correction/Roast/Challenge replies, TTS playback, and one-tap save to flashcards.
- **Games (`Games`)**: **Error Detective**, **Sentence Order**, and **Vocabulary Pairs** with `Livre` / `Revisar` / `Preparar` modes, session history, TTS playback, and a 45 XP daily game cap (UTC).
- **Study Plan & 50 Everyday Situations (`Study`)**: CEFR-tiered unit lessons (+25 XP each), 12-question adaptive placement test, and 50 everyday roleplay situations with category filters and direct handoff to Voice coaching.
- **Grammar Practice & Phrasebook (`Grammar`)**: 5 grammar topics (5 questions each: 3 MCQ + 2 fill-in-the-blank), **Continuar em voz com Chispa** context handoff, and a searchable personal phrasebook with TTS playback.
- **SM-2 Flashcards (`Cards`)**: Full spaced-repetition review (`Again` / `Hard` / `Good` / `Easy` with interval previews), manual card creation, topic-based card generation via `/api/flashcards`, pause/resume, delete, and pronunciation playback.
- **Progress Dashboard (`Progress`)**: Streak, total XP, daily UTC game XP cap, skill progress bars, recurring error memories, and recent activity feed.
- **Settings & Optional Cloud Sync (`Settings` / `Auth`)**: Global tutor memories CRUD, per-language **Kokoro-FastAPI** voice selection via `GET /api/tts`, manual **Voz do sistema** (browser Web Speech API) offline option, and optional Supabase Auth + 7-table sync.

## Architecture & Proxy Routes

- `server.ts` serves the Vite dev server (or `dist/` in production) and proxies external services server-side so secrets never reach the browser:
  - `GET /api/config`: reports AI key availability and public Supabase configuration.
  - `POST /api/chat`: proxies Qwen (`qwen4-35b-a3b-uncensored`) when `QWEN_API_KEY` is configured; transparently falls back to local sample replies otherwise.
  - `POST /api/flashcards`: generates flashcards via Qwen or local sample drafts.
  - `GET /api/tts` and `POST /api/tts`: proxies the Kokoro-FastAPI `/v1/audio/voices` catalog and `/v1/audio/speech` audio synthesis. If Kokoro fails, the error is surfaced honestly without silently switching to system TTS.
- Local persistence uses browser `localStorage` as the offline-first source of truth (replacing Room + DataStore).

## Running Locally

```bash
cp .env.example .env
# Optional: configure QWEN_API_KEY, KOKORO_FASTAPI_TTS_ENDPOINT, KOKORO_TTS_API_KEY,
# VITE_SUPABASE_URL, and VITE_SUPABASE_ANON_KEY
npm install
npm run dev
```

For production:

```bash
npm run build
NODE_ENV=production npm start
```
