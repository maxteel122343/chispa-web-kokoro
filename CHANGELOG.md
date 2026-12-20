# Changelog

## Unreleased

- Add a per-language Kokoro voice selector to Android and web, load the available voice catalog through the server-side TTS proxy, and recommend Brazilian Portuguese for Portuguese.
- Make Kokoro-FastAPI the default Android and web TTS mode, report failures without automatic voice fallback, and keep the system voice as a manual offline option.
- Stream tutor replies to Android and web, show partial responses, speak completed sections progressively, cap replies at 280 tokens and memories at five, and shorten continuous-mode silence to 1.2 seconds.
- Add a GitHub Actions workflow that builds a temporary-key-signed debug APK and publishes it as a seven-day artifact for testing.
