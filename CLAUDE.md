# Knowra

An Android research companion that you talk to. It answers out loud, with real sources.

## Voice first
Speaking is the main way to use Knowra. Chat and typing are the backup.
- Every feature must work by voice from start to finish, not only by touch.
- Ask Knowra is the first screen, and the microphone can be reached from every screen.
- Answers start with a few sentences that sound natural when read aloud. Details stay on the screen.
- After speaking, Knowra listens again, so a conversation needs one tap.
- Spoken commands live in `VoiceCommand.kt`. They run on the phone, without Gemini.
- No live speech-to-speech models: they cost too much. The phone turns speech into text, only text goes to the
  model, and the phone reads the reply aloud.

## Model
- All model calls go through `LLMProvider`, so the model can be changed or customized in one place.
- Later options, not built: custom instructions, and tools from an MCP server. An MCP server needs a backend.

## MVP
- Everything runs in the app with Firebase. Another backend can come later.
- No sample content and no buttons that only pretend to work.
- Sources and evidence ratings come from Google Search, never from what the model writes.
- Google's terms don't allow collecting search answers automatically or learning from them. People save answers one by
  one, and only their own notes are given to the model.
- Source links are kept in memory only. Google's terms don't allow saving them.
