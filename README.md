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
