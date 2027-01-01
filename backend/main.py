import os
import secrets
from typing import Annotated

import requests
from fastapi import FastAPI, File, Form, Header, HTTPException, UploadFile
from fastapi.responses import JSONResponse

app = FastAPI(title="Naija Voice to Text API", version="0.1.0")

SUNBIRD_URL = "https://api.sunbird.ai/tasks/audio/transcriptions"
MAX_AUDIO_BYTES = 25 * 1024 * 1024

# ISO 639-3 codes accepted by Sunbird's current speech-to-text endpoint.
SUPPORTED_LANGUAGES = {
    "ach", "afr", "aka", "amh", "bam", "bem", "ber", "cgg", "dag",
    "dga", "eng", "ewe", "fra", "ful", "hau", "ibo", "kab", "kau",
    "kik", "kin", "kln", "koo", "kpo", "led", "lgg", "lin", "lth",
    "lug", "luo", "luy", "mlg", "myx", "nbl", "nya", "nyn", "orm",
    "pcm", "ruc", "rwm", "sna", "som", "sot", "swa", "teo", "tsn",
    "ttj", "wol", "xho", "xog", "yor", "zul",
}

app = FastAPI(title="Naija Voice to Text API", version="0.1.0")


def verify_app_key(authorization: str | None) -> None:
    expected = os.getenv("APP_API_KEY", "")
    if not expected:
        raise HTTPException(status_code=503, detail="API is not configured")
    supplied = authorization.removeprefix("Bearer ").strip() if authorization else ""
    if not secrets.compare_digest(supplied, expected):
        raise HTTPException(status_code=401, detail="Invalid app API key")


@app.get("/health")
def health():
    return {"status": "ok", "service": "naija-voice-to-text"}


@app.get("/languages")
def languages():
    return {"languages": sorted(SUPPORTED_LANGUAGES), "count": len(SUPPORTED_LANGUAGES)}


@app.post("/transcribe")
async def transcribe(
    audio: Annotated[UploadFile, File(...)],
    language: Annotated[str, Form(...)],
    authorization: Annotated[str | None, Header()] = None,
):
    verify_app_key(authorization)

    language = language.strip().lower()
    if language not in SUPPORTED_LANGUAGES:
        raise HTTPException(status_code=422, detail="Unsupported language code")

    token = os.getenv("SUNBIRD_API_TOKEN", "")
    if not token:
        raise HTTPException(status_code=503, detail="Speech provider is not configured")

    content = await audio.read(MAX_AUDIO_BYTES + 1)
    if not content:
        raise HTTPException(status_code=400, detail="Audio file is empty")
    if len(content) > MAX_AUDIO_BYTES:
        raise HTTPException(status_code=413, detail="Audio exceeds the 25 MB limit")

    filename = audio.filename or "recording.wav"
    content_type = audio.content_type or "application/octet-stream"

    try:
        response = requests.post(
            SUNBIRD_URL,
            headers={"Authorization": f"Bearer {token}", "Accept": "application/json"},
            files={"audio": (filename, content, content_type)},
            data={"language": language},
            timeout=(15, 180),
        )
    except requests.RequestException:
        raise HTTPException(status_code=502, detail="Speech provider could not be reached")

    if response.status_code == 401:
        raise HTTPException(status_code=502, detail="Speech provider credentials were rejected")
    if response.status_code == 422:
        raise HTTPException(status_code=422, detail="Speech provider rejected the audio or language")
    if not response.ok:
        raise HTTPException(status_code=502, detail="Speech provider returned an error")

    try:
        result = response.json()
    except ValueError:
        raise HTTPException(status_code=502, detail="Speech provider returned an invalid response")

    transcript = result.get("audio_transcription")
    if not isinstance(transcript, str):
        raise HTTPException(status_code=502, detail="No transcript was returned")

    return JSONResponse({
        "transcription": transcript,
        "language": result.get("language", language),
        "duration_seconds": result.get("duration_seconds"),
        "provider": "Sunbird AI",
    })
