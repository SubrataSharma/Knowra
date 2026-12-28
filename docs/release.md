# Releasing Knowra

## Once
1. **Make the release key** and keep a copy somewhere safe. Without it the app can't be updated.
   ```bash
   keytool -genkeypair -v -keystore knowra-release.jks -alias knowra -keyalg RSA -keysize 2048 -validity 10000
   ```
2. **Tell Gradle about it.** Make `keystore.properties` next to `settings.gradle.kts`. Git ignores both files.
   ```properties
   storeFile=knowra-release.jks
   storePassword=...
   keyAlias=knowra
   keyPassword=...
   ```
3. **Firebase console**
   - Use a real project instead of `dummy-project-59f52`, and replace `app/google-services.json`.
   - Add the SHA-1 and SHA-256 of the release key and of the key Google Play signs with. Google sign-in needs them.
   - Turn on Crashlytics, and App Check with Play Integrity for Firestore and AI Logic.
   - Publish the database rules: `firebase deploy --only firestore:rules`.
   - Set up Grok as described in `docs/models.md`, with `ENFORCE_APP_CHECK=true`.
   - Set a budget alert. Gemini and Google Search cost money.
4. **Google Play:** use `docs/privacy-policy.md` as the privacy policy, and fill in the data safety form to match it.

## Every release
1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Run `./gradlew testDebugUnitTest :app:bundleRelease`. The file is in `app/build/outputs/bundle/release`.
3. Try it on a real phone: sign in with Google, ask by voice, play the briefing, open a source.

## Google's terms for answers from Google Search
Checked on 27 December 2026 against a summary of the Google Cloud terms. Read the current
[Gemini API terms](https://ai.google.dev/gemini-api/terms) before the release.

| Rule | In Knowra |
| --- | --- |
| Show the search suggestions with the answer, unchanged | Shown with every new answer |
| Show results only to the person who asked | Chats are private to the account |
| Don't store links, and don't track taps on them | Links are in memory only, and nothing is tracked |
| Keep answers only as chat history, for a limited time (two years in the Cloud terms, maybe less in the Gemini API terms) | **Open:** old chats aren't deleted automatically yet |
| Don't collect answers automatically or learn from them | People save answers one by one, and only their own notes go to the model |

Also check there: the minimum age, and whether the free tier may be used. On the free tier Google may use what people
ask to improve its products.
