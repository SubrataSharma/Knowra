import { initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { logger } from 'firebase-functions';
import { defineSecret } from 'firebase-functions/params';
import { HttpsError, onCall } from 'firebase-functions/v2/https';
import { askGrok as ask, countQuestion, GrokError, readRequest } from './grok.js';

initializeApp();
const apiKey = defineSecret('XAI_API_KEY');

/** Lets signed-in people ask Grok without the app ever holding the xAI key. */
export const askGrok = onCall(
  {
    secrets: [apiKey],
    timeoutSeconds: 120,
    maxInstances: 5,
    // Set in functions/.env once App Check works, so that only the real app can call this.
    enforceAppCheck: process.env.ENFORCE_APP_CHECK === 'true',
  },
  async ({ auth, data }) => {
    if (!auth) throw new HttpsError('unauthenticated', 'Sign in first.');
    const request = readRequest(data);
    if (!request) throw new HttpsError('invalid-argument', 'The question is missing or too long.');

    try {
      const usage = getFirestore().doc('serverOnly/grokUsage');
      const day = new Date().toISOString().slice(0, 10);
      await usage.firestore.runTransaction(async (transaction) => {
        const saved = (await transaction.get(usage)).data();
        transaction.set(usage, countQuestion(saved, day, auth.uid));
      });
      return await ask(request, apiKey.value());
    } catch (error) {
      // The question isn't logged, only why it failed.
      logger.warn('Grok gave no answer', { reason: error.reason, message: error.message });
      if (error instanceof GrokError && error.reason !== 'unavailable') {
        throw new HttpsError('resource-exhausted', 'Grok is at its limit.', error.reason);
      }
      throw new HttpsError('unavailable', 'Grok is not available.');
    }
  },
);
