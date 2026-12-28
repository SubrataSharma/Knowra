import assert from 'node:assert/strict';
import { test } from 'node:test';
import { askGrok, countQuestion, IN_TOTAL_A_DAY, PER_PERSON_A_DAY, readRequest } from './grok.js';

const question = { question: 'Is it faster?', instructions: 'Be brief.', earlierQuestions: ['What is sparse attention?'] };
const reply = (status, body) => async () => new Response(JSON.stringify(body), { status });

test('asks with web search, without storing, and returns the text and its sources', async () => {
  let sent;
  const answer = await askGrok(question, 'key', async (url, options) => {
    sent = { url, ...options, body: JSON.parse(options.body) };
    const url1 = { type: 'url_citation', url: 'https://a.com', title: '1' };
    return new Response(JSON.stringify({
      output: [
        { type: 'web_search_call' },
        { type: 'reasoning', summary: [] },
        { type: 'message', content: [{ type: 'output_text', text: 'Yes.[[1]](https://a.com)', annotations: [url1, url1] }] },
      ],
      usage: { input_tokens: 100, output_tokens: 10 },
    }));
  });
  assert.equal(sent.headers.Authorization, 'Bearer key');
  assert.equal(sent.body.store, false);
  assert.deepEqual(sent.body.tools, [{ type: 'web_search' }]);
  assert.match(sent.body.input[1].content, /What is sparse attention\?[^]*Is it faster\?/);
  assert.deepEqual(answer, {
    text: 'Yes.[[1]](https://a.com)', sources: ['https://a.com'], inputTokens: 100, outputTokens: 10, costMicros: 5260,
  });
});

test('tells a limit apart from other failures', async () => {
  await assert.rejects(askGrok(question, 'key', reply(429, {})), { reason: 'limit' });
  await assert.rejects(askGrok(question, 'key', reply(403, { error: 'no credits' })), { reason: 'unavailable' });
  await assert.rejects(askGrok(question, 'key', reply(200, { output: [] })), { reason: 'unavailable' });
});

test('limits each person and everyone together, and starts again the next day', () => {
  let saved;
  for (let i = 0; i < PER_PERSON_A_DAY; i++) saved = countQuestion(saved, 'monday', 'ada');
  assert.throws(() => countQuestion(saved, 'monday', 'ada'), { reason: 'day' });
  assert.equal(countQuestion(saved, 'monday', 'bob').total, PER_PERSON_A_DAY + 1);
  assert.deepEqual(countQuestion(saved, 'tuesday', 'ada'), { day: 'tuesday', total: 1, people: { ada: 1 } });
  assert.throws(() => countQuestion({ day: 'monday', total: IN_TOTAL_A_DAY, people: {} }, 'monday', 'eve'), { reason: 'day' });
});

test('refuses requests that are empty or too long', () => {
  assert.ok(readRequest(question));
  for (const bad of [null, {}, { question: ' ' }, { question: 'x'.repeat(8001) }, { question: 'a', earlierQuestions: 'b' }]) {
    assert.equal(readRequest(bad), null);
  }
});
