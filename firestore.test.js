const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set({
    userId: ALICE_UID,
    createdAt: now,
    updatedAt: now,
  }));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("image_history").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("contact_messages").add({
    userId: ALICE_UID,
    name: "Anon",
    email: "anon@example.com",
    message: "Hello",
    createdAt: now,
  }));
});

test("Owner can create and partially update UserProfile; rejects ghost fields & future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set({
    userId: ALICE_UID,
    email: "alice@example.com",
    displayName: "Alice",
    preferredLanguage: "en",
    themeDark: true,
    createdAt: created,
    updatedAt: created,
  }));

  await assertSucceeds(profileRef.update({
    preferredLanguage: "si",
    rememberedName: "Alice",
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Reject immutable createdAt change
  await assertFails(profileRef.update({
    createdAt: new Date(Date.now() - 500),
    updatedAt: new Date(Date.now() - 500),
  }));

  // Reject ghost field
  await assertFails(profileRef.update({
    isAdmin: true,
    updatedAt: new Date(Date.now() - 500),
  }));

  // Reject invalid language enum
  await assertFails(profileRef.update({
    preferredLanguage: "xx",
    updatedAt: new Date(Date.now() - 500),
  }));

  // Reject future timestamp on fresh profile
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(BOB_UID).set({
    userId: BOB_UID,
    createdAt: new Date(Date.now() + 60000),
    updatedAt: new Date(Date.now() + 60000),
  }));
});

test("Image history isolates users, enforces schema, allows list/delete, rejects update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const imgRef = aliceDb.collection("users").doc(ALICE_UID).collection("image_history").doc("img_001");

  await assertSucceeds(imgRef.set({
    userId: ALICE_UID,
    prompt: "Cyberpunk lotus lake at sunset",
    thumbnailBase64: "abc123",
    aspectRatio: "1:1",
    imageToImage: false,
    createdAt: now,
  }));

  // Reject @DocumentId "id" key inside document
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("image_history").doc("img_002").set({
      id: "img_002",
      userId: ALICE_UID,
      prompt: "Bad doc",
      aspectRatio: "1:1",
      imageToImage: false,
      createdAt: now,
    })
  );

  // Alice can list her own history (including empty subcollection for Bob)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("image_history").orderBy("createdAt", "desc").get());
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).collection("image_history").get());

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("image_history").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("image_history").doc("img_001").delete());

  // Update denied (immutable history)
  await assertFails(imgRef.update({ prompt: "Tampered" }));

  // Owner delete allowed
  await assertSucceeds(imgRef.delete());
});

test("Contact messages are owner-create, owner-read, and immutable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const msgRef = aliceDb.collection("users").doc(ALICE_UID).collection("contact_messages").doc("msg_001");

  await assertSucceeds(msgRef.set({
    userId: ALICE_UID,
    name: "Alice",
    email: "alice@example.com",
    message: "Great app!",
    createdAt: now,
  }));

  await assertSucceeds(msgRef.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("contact_messages").doc("msg_001").get());
  await assertFails(msgRef.update({ message: "Edited" }));
  await assertFails(msgRef.delete());
});
