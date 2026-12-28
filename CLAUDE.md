# Knowra

An Android research companion that you talk to. It answers out loud, with real sources.

## Voice first
Speaking is the main way to use Knowra. Chat and typing are the backup.
- Every feature must work by voice from start to finish, not only by touch.
- Ask Knowra is the first screen, and the microphone can be reached from every screen.
- Answers start with a few sentences that sound natural when read aloud. Details stay on the screen.
- After speaking, Knowra listens again, so a conversation needs one tap.
- Spoken commands live in `VoiceCommand.kt`. They run on the phone, without Gemini.
- Knowra listens, answers and speaks in English, Bengali and Hindi (`VoiceLanguage`). A new command needs phrases and a
  reply in all three.
- No live speech-to-speech models: they cost too much. The phone turns speech into text, only text goes to the
  model, and the phone reads the reply aloud.

## Model
- All model calls go through `LLMProvider`. `ModelSwitcher` uses the best model that is available (see `docs/models.md`).
- API keys never go into the app or the repository. Grok's key is only in the `functions/` Firebase Function.
- Notes that start with "from now on" are the person's instructions for how to answer.
- Later option, not built: tools from an MCP server. It needs a backend.

## MVP
- Everything runs in the app with Firebase. Another backend can come later.
- No sample content and no buttons that only pretend to work.
- Sources and evidence ratings come from the web search (Google's, or xAI's for Grok), never from what the model writes.
- Never send answers from Google Search to another company's model. Grok only gets the questions and notes.
- Google's terms don't allow collecting search answers automatically or learning from them. People save answers one by
  one, and only their own notes are given to the model.
- Source links are kept in memory only. Google's terms don't allow saving them.
