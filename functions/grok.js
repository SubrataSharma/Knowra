// Everything about asking Grok that works without Firebase, so it can be tested alone.

/** See https://docs.x.ai/developers/models for newer models. */
export const MODEL = 'grok-4.7';
const PRICE = { input: 2, output: 6, search: 5000 }; // Micro-dollars per token, and per search.

export const PER_PERSON_A_DAY = 30;
export const IN_TOTAL_A_DAY = 200;

/** Why there is no answer: "limit", "day" or "unavailable". */
export class GrokError extends Error {
  constructor(reason, detail) {
    super(detail ?? reason);
    this.reason = reason;
  }
}

/** Checks what the app sent. Returns null if it isn't usable. */
export function readRequest(data) {
  const isText = (value, max) => typeof value === 'string' && value.length <= max;
  const { question, instructions = '', earlierQuestions = [] } = data ?? {};
  if (!isText(question, 8000) || !question.trim() || !isText(instructions, 20000)) return null;
  if (!Array.isArray(earlierQuestions) || earlierQuestions.length > 5) return null;
  if (!earlierQuestions.every((it) => isText(it, 8000))) return null;
  return { question, instructions, earlierQuestions };
}

/**
 * Counts one more question. A single record that starts again every day limits the bill, and forgets who asked.
 * Throws if the person or everyone together has asked too much today.
 */
export function countQuestion(saved, day, userId) {
  const today = saved?.day === day ? saved : { day, total: 0, people: {} };
  const asked = today.people[userId] ?? 0;
  if (asked >= PER_PERSON_A_DAY || today.total >= IN_TOTAL_A_DAY) throw new GrokError('day');
  return { day, total: today.total + 1, people: { ...today.people, [userId]: asked + 1 } };
}

export async function askGrok({ question, instructions, earlierQuestions }, apiKey, send = fetch) {
  const context = earlierQuestions.length
    ? `Earlier in this conversation I asked:\n${earlierQuestions.map((it) => `- ${it}`).join('\n')}\n\nNow my question is:\n`
    : '';
  const response = await send('https://api.x.ai/v1/responses', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${apiKey}` },
    body: JSON.stringify({
      model: MODEL,
      store: false,
      max_output_tokens: 8192,
      tools: [{ type: 'web_search' }],
      input: [
        { role: 'system', content: `${instructions}\nKeep the citations that the web search tool adds to the text.` },
        { role: 'user', content: context + question },
      ],
    }),
    signal: AbortSignal.timeout(110_000),
  });
  if (!response.ok) {
    const detail = `xAI ${response.status}: ${(await response.text()).slice(0, 300)}`;
    throw new GrokError(response.status === 429 ? 'limit' : 'unavailable', detail);
  }
  return readAnswer(await response.json());
}

export function readAnswer({ output = [], usage = {} }) {
  const parts = output.filter((it) => it.type === 'message').flatMap((it) => it.content ?? [])
    .filter((it) => it.type === 'output_text');
  const text = parts.map((it) => it.text ?? '').join('');
  if (!text.trim()) throw new GrokError('unavailable', 'xAI sent no text');
  const urls = parts.flatMap((it) => it.annotations ?? []).filter((it) => it.type === 'url_citation').map((it) => it.url);
  const inputTokens = usage?.input_tokens ?? 0;
  const outputTokens = usage?.output_tokens ?? 0;
  const searches = output.filter((it) => it.type === 'web_search_call').length;
  return {
    text,
    sources: [...new Set(urls)],
    inputTokens,
    outputTokens,
    costMicros: inputTokens * PRICE.input + outputTokens * PRICE.output + searches * PRICE.search,
  };
}
