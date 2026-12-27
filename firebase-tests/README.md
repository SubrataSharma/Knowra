# Firebase emulator tests

Checks `firestore.rules` and the Delete Account steps against local Auth and Firestore emulators.
The `demo-` project ID keeps the tests from reaching any live Firebase project.

Needs Node 20+ and Java 21. firebase-tools is kept at version 14 because newer versions need Java 25.

```bash
npm ci
```

```bash
npm test
```
