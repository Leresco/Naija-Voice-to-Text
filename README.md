# Naija Voice to Text

An Android speech-to-text app focused on Nigerian languages, with an extensible language list and editable transcripts.

## Current MVP
- Native Android speech recognition using the speech service installed on the device.
- Language selection for Nigerian and international languages.
- Editable transcript area, copy, share, and clear actions.
- Gold, cream, and dark visual styling.

## Important language-support note
The app exposes language choices, but actual recognition depends on the speech-recognition provider installed on the phone. A language appearing in the list does **not** guarantee that the provider supports it or recognizes it accurately. Hausa, Yoruba, Igbo, Nigerian Pidgin, Fulfulde, Kanuri, Tiv, and Nupe need real-device and native-speaker testing.

The first version uses Android's available speech-recognition service. A dedicated African-language ASR backend (for example, a self-hosted or commercial provider) can be integrated behind the app's transcription interface once API access, pricing, privacy terms, and language coverage are verified. Do not put provider API secrets in the Android app.

## Build
Requires JDK 17, Android SDK 35, and Gradle 8.9.

```bash
gradle --no-daemon assembleDebug
gradle --no-daemon testDebugUnitTest
```

## African-language AI transcription backend (new)

The `backend/` folder contains a FastAPI service that securely proxies audio to Sunbird AI's speech-to-text endpoint. The provider token stays on the server; it must never be embedded in the Android APK or committed to Git.

The provider's current 51-language speech-to-text catalog includes Hausa (`hau`), Yoruba (`yor`), Igbo (`ibo`), Nigerian Pidgin (`pcm`), Fulfulde/Fulani (`ful`), and Kanuri (`kau`). Tiv and Nupe are not in this provider's current published 51-language list. Language quality varies, so native-speaker testing is still required.

### Deploy the backend

1. Create an account and obtain an API token at https://api.sunbird.ai/register.
2. Deploy this repository using the included `render.yaml` (or build `backend/Dockerfile` on another host).
3. Set two secret environment variables in the hosting dashboard:
   - `SUNBIRD_API_TOKEN`: your Sunbird API token.
   - `APP_API_KEY`: a long, random secret used by the Android app to authenticate to your backend.
4. Never put either secret in source control. The `.env.example` file contains placeholders only.
5. Check `https://YOUR-BACKEND/health` after deployment.

### Backend endpoints

- `GET /health`: service health check.
- `GET /languages`: language codes accepted by the provider.
- `POST /transcribe`: multipart fields `audio` and `language`; requires `Authorization: Bearer YOUR_APP_API_KEY`. Maximum upload size is 25 MB.

Example language codes: Hausa `hau`, Yoruba `yor`, Igbo `ibo`, Nigerian Pidgin `pcm`, Fulfulde `ful`, Kanuri `kau`.

**Current integration status:** The backend scaffold is committed, but it is not deployed or connected to the Android app yet. A Sunbird account/token and a hosting deployment are required before cloud transcription can work. The current Android app continues to use the phone's speech-recognition service.

Provider documentation: https://docs.sunbird.ai/ and https://api.sunbird.ai/tutorial
