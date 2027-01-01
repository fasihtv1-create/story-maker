const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validStoryPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "The Lantern of Aether",
    genre: "FANTASY",
    synopsis: "A young scholar discovers a lantern that remembers forgotten skies.",
    status: "DRAFT",
    favorite: false,
    language: "English",
    writingStyle: "Cinematic",
    endingType: "UNEXPECTED",
    storyLength: "MEDIUM",
    characterIds: ["char_1"],
    chapterCount: 1,
    wordCount: 420,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validChapterPayload(uid, storyId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    storyId,
    chapterNumber: 1,
    title: "Chapter 1: Spark",
    content: "The lantern hummed softly against the twilight rain.",
    summary: "Lina finds the lantern in the archive.",
    wordCount: 8,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validCharacterPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Lina Solis",
    age: "21",
    role: "Protagonist",
    appearance: "Petite with a silver compass pendant",
    personality: "Curious, gentle, fiercely loyal",
    hairColor: "Auburn",
    eyeColor: "Amber",
    clothing: "Indigo wool cloak",
    background: "Raised in the Cloudspire observatory.",
    relationships: "Best friend to Tariq",
    accentHex: "#8B5CF6",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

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

test("Unauthenticated users cannot read or write stories, chapters, characters, or profiles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/stories`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/stories/story_1`).set(validStoryPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/characters/char_1`).set(validCharacterPayload(ALICE_UID))
  );
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/profile/info`).get());
});

test("Owner can create, read, list, partially update, and delete story and chapter", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const storyRef = aliceDb.doc(`users/${ALICE_UID}/stories/story_1`);
  const chapterRef = aliceDb.doc(`users/${ALICE_UID}/stories/story_1/chapters/chap_1`);

  await assertSucceeds(storyRef.set(validStoryPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/stories`).get());
  await assertSucceeds(
    storyRef.update({
      title: "The Lantern of Aether: Revised",
      favorite: true,
      lastReadAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(chapterRef.set(validChapterPayload(ALICE_UID, "story_1")));
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/stories/story_1/chapters`).get()
  );
  await assertSucceeds(
    chapterRef.update({
      content: "Updated chapter text.",
      wordCount: 3,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  await assertSucceeds(chapterRef.delete());
  await assertSucceeds(storyRef.delete());
});

test("Cross-user access is strictly denied across all subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.doc(`users/${BOB_UID}/stories/b_story`).set(validStoryPayload(BOB_UID));
    await adminDb
      .doc(`users/${BOB_UID}/stories/b_story/chapters/c1`)
      .set(validChapterPayload(BOB_UID, "b_story"));
    await adminDb
      .doc(`users/${BOB_UID}/characters/b_char`)
      .set(validCharacterPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.doc(`users/${BOB_UID}/stories/b_story`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/stories`).get());
  await assertFails(
    aliceDb.doc(`users/${BOB_UID}/stories/b_story`).update({ favorite: true })
  );
  await assertFails(aliceDb.doc(`users/${BOB_UID}/characters/b_char`).get());
  await assertFails(
    aliceDb.doc(`users/${BOB_UID}/stories/b_story/chapters/c1`).get()
  );
});

test("Invalid fields, ghost fields, future timestamps, and immutable mutations fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Ghost @DocumentId `id` field must fail
  await assertFails(
    aliceDb
      .doc(`users/${ALICE_UID}/stories/bad_id`)
      .set(validStoryPayload(ALICE_UID, { id: "bad_id" }))
  );

  // Invalid genre must fail
  await assertFails(
    aliceDb
      .doc(`users/${ALICE_UID}/stories/bad_genre`)
      .set(validStoryPayload(ALICE_UID, { genre: "SCIFI" }))
  );

  // Future timestamp must fail
  await assertFails(
    aliceDb
      .doc(`users/${ALICE_UID}/stories/future_ts`)
      .set(validStoryPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Valid story then attempt immutable createdAt change
  const storyRef = aliceDb.doc(`users/${ALICE_UID}/stories/valid_s`);
  await assertSucceeds(storyRef.set(validStoryPayload(ALICE_UID)));
  await assertFails(
    storyRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Owner can manage characters and private profile safely", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const charRef = aliceDb.doc(`users/${ALICE_UID}/characters/char_1`);
  await assertSucceeds(charRef.set(validCharacterPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/characters`).get());
  await assertSucceeds(
    charRef.update({
      background: "Expanded AI backstory.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  const now = new Date(Date.now() - 2000);
  const profileRef = aliceDb.doc(`users/${ALICE_UID}/profile/info`);
  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      displayName: "Alice Writer",
      email: "alice@example.com",
      penName: "A. Starlight",
      bio: "Dreamer of cozy mysteries.",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(profileRef.get());
});
