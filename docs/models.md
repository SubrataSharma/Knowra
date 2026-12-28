# AI models

Knowra answers with the best model that is available and switches by itself. The order is in `ModelConfiguration.kt`,
and the switching is in `ModelSwitcher.kt`.

| | Deep Research | Other modes |
| --- | --- | --- |
| 1 | Gemini 4 Hydrogen | Gemini 3.8 Flash |
| 2 | Grok | Gemini 4 Hydrogen |
| 3 | Gemini 3.8 Flash | Grok |
| 4 | Gemini 3.5 Flash-Lite | Gemini 3.5 Flash-Lite |
| Last | The Gemini models again, without a web search | The same |

- A model that is at its limit or doesn't work rests for at least a minute, and longer each time it fails again.
- An answer without a web search says so out loud and has no sources. The daily briefing is never made that way.
- Without an internet connection, or when the question itself is refused, no other model is tried.
- Once an answer has started to appear, Knowra doesn't switch.

## If every question reaches a limit
According to [Google's price list](https://ai.google.dev/gemini-api/docs/pricing), the free tier of these Gemini models
doesn't include Google Search. Knowra searches for every question, so on the free tier it can only answer from memory.
To get sources, link a billing account to the Firebase project (the Blaze plan), and set a budget alert first.
See [Firebase AI Logic pricing](https://firebase.google.com/docs/ai-logic/pricing).

## Setting up Grok
Grok is skipped until this is done. The xAI key stays in Firebase: never put it in the app or in this repository.

1. Put the Firebase project on the Blaze plan, and create an API key with credit at https://console.x.ai.
2. Save the key. The command asks for it.
   ```bash
   npx firebase-tools functions:secrets:set XAI_API_KEY --project dummy-project-59f52
   ```
3. Install and deploy the function.
   ```bash
   npm ci --prefix functions
   ```
   ```bash
   npx firebase-tools deploy --only functions --project dummy-project-59f52
   ```

Each person can ask Grok 30 questions a day, and everyone together 200. Change this, or the Grok model, in
`functions/grok.js` and deploy again. Before a public release, put `ENFORCE_APP_CHECK=true` in `functions/.env`, so that
only the real app can use it.
