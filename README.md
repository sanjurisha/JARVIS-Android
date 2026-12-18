# JARVIS Android Assistant — Version 3 (AI Brain starter)

## What V3 adds
- AI chat screen: type a question and tap **ASK JARVIS AI**.
- Unknown spoken commands are sent to the AI backend for a conversational answer.
- Existing Hindi/English speech input, text-to-speech, Wake Mode experiment, flashlight, YouTube, WhatsApp, search, date/time and dialer remain.
- AI calls use the OpenAI Responses API through a separate backend. The API key is never stored in the Android app.

## Important: one-time setup is still required
This is a source project, not a ready-to-use APK. The AI feature will not connect until you deploy the backend and enter its HTTPS URL. An OpenAI API key and API billing/credits may be required; ChatGPT subscription and API billing are separate. Never send your API key to anyone or paste it into Android source code.

### 1. Set up the backend
1. Create an OpenAI API key from the OpenAI Platform. Keep it private.
2. Deploy the `ai-backend` folder to a trusted Node.js 20+ hosting service that provides HTTPS and secret environment variables.
3. Set environment variables on that host: `OPENAI_API_KEY` (your secret key), `OPENAI_MODEL` (default `gpt-6.3-astra`), and optionally `PORT`.
4. Start the service with `npm start`. Check `https://YOUR-HOST/health` and expect `{"ok":true,"service":"JARVIS AI"}`.
5. Add basic rate limiting and access control before sharing the backend publicly. Do not expose an unrestricted public endpoint.

### 2. Connect Android app
1. Open `app/src/main/java/com/personal/jarvis/MainActivity.kt`.
2. Find `aiBackendUrl` and replace the placeholder with your deployed HTTPS URL ending in `/chat`.
3. Open the project in Android Studio, sync Gradle, and run it on your Android phone.
4. Type a question or speak a question. Existing built-in phone commands continue to be handled locally.

## Security and privacy
- The API key belongs only on the backend host as an environment secret. Never embed it in the APK, Git repository, screenshots, or chat.
- Messages sent to AI are transmitted to your backend and the OpenAI API for processing. Do not send passwords, OTPs, banking details, or other sensitive information.
- Use HTTPS. Add authentication/rate limits to your backend before production use. This starter backend is intentionally minimal and is not production-hardened.
- Calls open the dialer for your confirmation; the app does not silently place calls or send messages. Wake Mode is experimental and requires a visible foreground notification.

## Build
Open this folder in Android Studio and run the `app` configuration. This ZIP contains source code, not a signed APK.
