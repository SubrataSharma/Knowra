import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { after, beforeEach, test } from 'node:test';
import { deleteApp, initializeApp } from 'firebase/app';
import { connectAuthEmulator, createUserWithEmailAndPassword, deleteUser, getAuth } from 'firebase/auth';
import {
  collection, connectFirestoreEmulator, deleteDoc, doc, getDoc, getDocs, getFirestore, setDoc, setLogLevel,
} from 'firebase/firestore';

setLogLevel('silent'); // Denied requests are expected here.

const read = (path) => readFileSync(new URL(`../${path}`, import.meta.url), 'utf8');

// The collections the app deletes, taken from the app so that the two cannot drift apart.
const repository = read('core/firebase/src/main/java/com/knowra/core/firebase/firestore/FirestoreUserRepository.kt');
const deletedCollections = [...repository.match(/USER_COLLECTIONS = listOf\(([^)]*)\)/)[1].matchAll(/"(\w+)"/g)]
  .map((match) => match[1]);

const apps = [];
let alice, bob, guest, home;

function client() {
  const app = initializeApp({ projectId: 'demo-knowra', apiKey: 'demo' }, `app-${apps.length}`);
  apps.push(app);
  const auth = getAuth(app);
  const db = getFirestore(app);
  connectAuthEmulator(auth, 'http://127.0.0.1:9099', { disableWarnings: true });
  connectFirestoreEmulator(db, '127.0.0.1', 8080);
  return { auth, db };
}

async function signedInClient() {
  const user = client();
  await createUserWithEmailAndPassword(user.auth, `user-${apps.length}@example.com`, 'secret123');
  return user;
}

const assertDenied = (promise) => assert.rejects(promise, { code: 'permission-denied' });
const documentsIn = async (path) => (await getDocs(collection(alice.db, path))).docs;

beforeEach(async () => {
  [alice, bob] = [await signedInClient(), await signedInClient()];
  guest = client(); // Not signed in.
  home = `users/${alice.auth.currentUser.uid}`;
  await setDoc(doc(alice.db, home), { displayName: 'Alice' });
  await setDoc(doc(alice.db, `${home}/conversations/c1`), { title: 'Chat' });
  await setDoc(doc(alice.db, `${home}/conversations/c1/messages/m1`), { content: 'Hello' });
  for (const name of deletedCollections) await setDoc(doc(alice.db, `${home}/${name}/item`), { value: 1 });
});

after(() => Promise.all(apps.map(deleteApp)));

test('users can only reach their own data', async () => {
  const paths = [home, `${home}/conversations/c1`, `${home}/conversations/c1/messages/m1`,
    ...deletedCollections.map((name) => `${home}/${name}/item`)];
  for (const path of paths) {
    assert.ok((await getDoc(doc(alice.db, path))).exists(), path);
    for (const other of [bob, guest]) {
      await assertDenied(getDoc(doc(other.db, path)));
      await assertDenied(setDoc(doc(other.db, path), { stolen: true }));
      await assertDenied(deleteDoc(doc(other.db, path)));
    }
  }
});

test('the shared knowledge base is read-only and needs sign-in', async () => {
  const pack = 'domainPacks/p1';
  const topic = `${pack}/topics/t1`;
  for (const path of [pack, topic, `${topic}/sources/s1`, `${topic}/developments/d1`]) {
    await getDoc(doc(alice.db, path));
    await assertDenied(setDoc(doc(alice.db, path), { title: 'Changed' }));
    await assertDenied(getDoc(doc(guest.db, path)));
  }
});

test('Delete Account covers every user collection in the rules', () => {
  const userRules = read('firestore.rules').split('match /users/{userId}')[1].split('match /domainPacks')[0];
  const inRules = [...userRules.matchAll(/match \/(\w+)\/\{/g)].map((match) => match[1]);
  // Conversations and their messages are deleted separately from the plain collections.
  assert.deepEqual(inRules.sort(), ['conversations', 'messages', ...deletedCollections].sort());
});

// Follows the same steps as FirestoreUserRepository.deleteUserData, then deletes the login.
test('Delete Account can remove everything, then access ends', async () => {
  const deleteAll = async (path) => {
    for (const item of await documentsIn(path)) await deleteDoc(item.ref);
  };
  for (const conversation of await documentsIn(`${home}/conversations`)) {
    await deleteAll(`${conversation.ref.path}/messages`);
    await deleteDoc(conversation.ref);
  }
  for (const name of deletedCollections) await deleteAll(`${home}/${name}`);
  await deleteDoc(doc(alice.db, home));

  for (const path of ['conversations', 'conversations/c1/messages', ...deletedCollections]) {
    assert.equal((await documentsIn(`${home}/${path}`)).length, 0, path);
  }
  assert.equal((await getDoc(doc(alice.db, home))).exists(), false);

  await deleteUser(alice.auth.currentUser);
  await assertDenied(getDoc(doc(alice.db, home)));
});
