# Changelog

## Unreleased

- Require an authenticated Supabase session for web and Android Qwen/Kokoro service calls, and route Android Qwen requests through the server-side proxy so provider keys stay off-device.
- Add a per-language Kokoro voice selector to Android and web, load the available voice catalog through the server-side TTS proxy, and recommend Brazilian Portuguese for Portuguese.
- Make Kokoro-FastAPI the default Android and web TTS mode, report failures without automatic voice fallback, and keep the system voice as a manual offline option.
