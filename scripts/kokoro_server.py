import io
import gc
import os
import threading
from functools import lru_cache

os.environ.setdefault("OMP_NUM_THREADS", "1")
os.environ.setdefault("MKL_NUM_THREADS", "1")
os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("NUMEXPR_NUM_THREADS", "1")
os.environ.setdefault("KMP_DUPLICATE_LIB_OK", "TRUE")

import numpy as np
import soundfile
import torch
from fastapi import FastAPI, HTTPException
from fastapi.responses import Response
from kokoro import KPipeline
from pydantic import BaseModel

app = FastAPI(title="Chispa Kokoro TTS")
generation_lock = threading.Lock()

torch.set_num_threads(1)
torch.set_num_interop_threads(1)
torch.backends.mkldnn.enabled = False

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

    with generation_lock:
        pipeline = get_pipeline(lang_code)
        chunks = []
        with torch.inference_mode():
            for result in pipeline(text, voice=voice, speed=1.0, split_pattern=r"\n+"):
                if result.audio is not None:
                    chunks.append(result.audio.detach().cpu())

        if not chunks:
            raise HTTPException(status_code=502, detail="Kokoro não gerou áudio.")

        audio = torch.cat(chunks).numpy()
        del chunks
        gc.collect()
        return audio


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
