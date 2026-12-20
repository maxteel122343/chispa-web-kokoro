import io
from functools import lru_cache

import numpy as np
import soundfile
import torch
from fastapi import FastAPI, HTTPException
from fastapi.responses import Response
from kokoro import KPipeline
from pydantic import BaseModel

app = FastAPI(title="Chispa Kokoro TTS")

LANGUAGE_CODES = {
    "en-US": "a",
    "en-GB": "b",
    "es-ES": "e",
    "fr-FR": "f",
    "hi-IN": "h",
    "it-IT": "i",
    "ja-JP": "j",
    "pt-BR": "p",
    "zh-CN": "z",
}


class SpeechRequest(BaseModel):
    text: str | None = None
    input: str | None = None
    voice: str = "af_heart"
    language: str = "en-US"
    model: str = "kokoro"
    response_format: str = "wav"


@lru_cache(maxsize=8)
def get_pipeline(lang_code: str) -> KPipeline:
    return KPipeline(lang_code=lang_code, device="cpu")


def render_audio(text: str, voice: str, language: str) -> np.ndarray:
    lang_code = LANGUAGE_CODES.get(language)
    if lang_code is None:
        raise HTTPException(
            status_code=400,
            detail=f"Idioma não suportado pelo Kokoro: {language}",
        )

    pipeline = get_pipeline(lang_code)
    chunks = []
    for result in pipeline(text, voice=voice, speed=1.0, split_pattern=r"\n+"):
        if result.audio is not None:
            chunks.append(result.audio.detach().cpu())

    if not chunks:
        raise HTTPException(status_code=502, detail="Kokoro não gerou áudio.")

    return torch.cat(chunks).numpy()


@app.post("/v1/audio/speech")
def speech(request: SpeechRequest) -> Response:
    text = (request.input or request.text or "").strip()
    if not text:
        raise HTTPException(status_code=400, detail="Texto vazio.")

    audio = render_audio(text, request.voice, request.language)
    buffer = io.BytesIO()
    soundfile.write(buffer, audio, 24000, format="WAV")
    buffer.seek(0)
    return Response(
        content=buffer.getvalue(),
        media_type="audio/wav",
        headers={"Cache-Control": "no-store"},
    )


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}


if __name__ == "__main__":
    import uvicorn

    uvicorn.run(app, host="127.0.0.1", port=8880)
