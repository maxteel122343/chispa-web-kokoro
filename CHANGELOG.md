# Changelog

## Unreleased

- Add four Chromocode color modes to the Reader, mapping translation word order and inserted words onto the original text in both standard and eye-guided reading.
- Add a per-language Kokoro voice selector to Android and web, load the available voice catalog through the server-side TTS proxy, and recommend Brazilian Portuguese for Portuguese.
- Make Kokoro-FastAPI the default Android and web TTS mode, report failures without automatic voice fallback, and keep the system voice as a manual offline option.
- Add local MediaPipe gaze and asymmetric facial controls to the Reader, with neutral calibration, signal smoothing, return-to-neutral gating, and persistent high, balanced, and precise sensitivity presets.
