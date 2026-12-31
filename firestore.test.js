import { createRequire } from "node:module";
import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";

const require = createRequire(import.meta.url);
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CAROL_UID = "carol_uid_003";
const WORKSPACE_ID = "ws_family_2026_01";
const INVITE_CODE = "KF7A9C2E";
const PIN_HASH = "a".repeat(64);
const PIN_SALT = "0123456789abcdef0123456789abcdef";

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

function workspacePayload(ownerUid, memberUids = [ownerUid], ts = new Date(Date.now() - 2000)) {
  return {
    name: "Sharma Family",
    ownerUid,
    memberUids,
    inviteCode: INVITE_CODE,
    pinHash: PIN_HASH,
    pinSalt: PIN_SALT,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("workspaces").doc(WORKSPACE_ID).get());
  await assertFails(unauth.collection("invites").doc(INVITE_CODE).get());
  await assertFails(
    unauth.collection("workspaces").doc(WORKSPACE_ID).collection("data").doc("albums").get()
  );
  await assertFails(
    unauth.collection("workspaces").doc(WORKSPACE_ID).set(workspacePayload(ALICE_UID))
  );
});

test("User profile is strictly isolated to owner", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      activeWorkspaceId: WORKSPACE_ID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({ displayName: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      id: ALICE_UID, // forbidden extra field
      userId: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Workspace creation, invite lookup (no list), self-join, and member query alignment", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const carol = testEnv.authenticatedContext(CAROL_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  const batch = alice.batch();
  const wsRef = alice.collection("workspaces").doc(WORKSPACE_ID);
  batch.set(wsRef, workspacePayload(ALICE_UID, [ALICE_UID], ts));
  batch.set(alice.collection("invites").doc(INVITE_CODE), {
    workspaceId: WORKSPACE_ID,
    workspaceName: "Sharma Family",
    ownerUid: ALICE_UID,
    createdAt: ts,
  });
  for (const bucket of ["folders", "albums", "flags"]) {
    batch.set(wsRef.collection("data").doc(bucket), {
      entries: {},
      updatedBy: ALICE_UID,
      updatedAt: ts,
    });
  }
  await assertSucceeds(batch.commit());

  // Non-member cannot create bucket in someone else's workspace
  await assertFails(
    bob.collection("workspaces").doc("ws_fake_nonmember").collection("data").doc("folders").set({
      entries: {},
      updatedBy: BOB_UID,
      updatedAt: ts,
    })
  );

  // Listing invites is forbidden
  await assertFails(bob.collection("invites").get());
  // Exact invite get works for signed-in user
  await assertSucceeds(bob.collection("invites").doc(INVITE_CODE).get());

  // Non-member cannot read workspace or data before joining
  await assertFails(bob.collection("workspaces").doc(WORKSPACE_ID).get());
  await assertFails(bob.collection("workspaces").get()); // unfiltered list fails

  // Filtered member list works for Alice
  await assertSucceeds(
    alice.collection("workspaces").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Bob self-joins workspace with exact workspaceId
  await assertSucceeds(
    bob.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Carol cannot inject Bob or alter ownerUid / pinHash during self-join
  await assertFails(
    carol.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ALICE_UID, BOB_UID, CAROL_UID],
      pinHash: "b".repeat(64),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("workspaces").doc(WORKSPACE_ID).update({
      name: "Future Name",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Sync buckets ('folders', 'albums', 'flags') enforce workspace membership and reject invalid bucket IDs", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = new Date(Date.now() - 5000);
    await db.collection("workspaces").doc(WORKSPACE_ID).set(workspacePayload(ALICE_UID, [ALICE_UID, BOB_UID], ts));
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const carol = testEnv.authenticatedContext(CAROL_UID).firestore();
  const ts = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.collection("workspaces").doc(WORKSPACE_ID).collection("data").doc("albums").set({
      entries: {
        alb_1: {
          name: "Diwali 2026",
          coverItemId: "drive_id_123",
          itemIds: ["drive_id_123", "drive_id_456"],
          updatedBy: ALICE_UID,
        },
      },
      updatedBy: ALICE_UID,
      updatedAt: ts,
    })
  );

  // Bob (member) can read and update albums bucket
  await assertSucceeds(
    bob.collection("workspaces").doc(WORKSPACE_ID).collection("data").doc("albums").get()
  );
  await assertSucceeds(
    bob.collection("workspaces").doc(WORKSPACE_ID).collection("data").doc("albums").update({
      "entries.alb_2": {
        name: "Goa Trip",
        coverItemId: "drive_id_789",
        itemIds: ["drive_id_789"],
        updatedBy: BOB_UID,
      },
      updatedBy: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Listing data buckets is forbidden (client reads exact known docs)
  await assertFails(alice.collection("workspaces").doc(WORKSPACE_ID).collection("data").get());
  // Invalid bucket ID rejected
  await assertFails(
    alice.collection("workspaces").doc(WORKSPACE_ID).collection("data").doc("secrets").set({
      entries: {},
      updatedBy: ALICE_UID,
      updatedAt: ts,
    })
  );
  // Carol (non-member) denied
  await assertFails(
    carol.collection("workspaces").doc(WORKSPACE_ID).collection("data").doc("albums").get()
  );
  // Shadow extra field rejected
  await assertFails(
    alice.collection("workspaces").doc(WORKSPACE_ID).collection("data").doc("flags").set({
      entries: {},
      extraField: true,
      updatedBy: ALICE_UID,
      updatedAt: ts,
    })
  );
});

test("Owner can delete workspace, buckets, and invite; non-owner cannot delete", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = new Date(Date.now() - 5000);
    const wsRef = db.collection("workspaces").doc(WORKSPACE_ID);
    await wsRef.set(workspacePayload(ALICE_UID, [ALICE_UID, BOB_UID], ts));
    await db.collection("invites").doc(INVITE_CODE).set({
      workspaceId: WORKSPACE_ID,
      workspaceName: "Sharma Family",
      ownerUid: ALICE_UID,
      createdAt: ts,
    });
    for (const bucket of ["folders", "albums", "flags"]) {
      await wsRef.collection("data").doc(bucket).set({
        entries: {},
        updatedBy: ALICE_UID,
        updatedAt: ts,
      });
    }
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  // Non-owner cannot delete buckets, invite, or workspace
  await assertFails(bob.collection("workspaces").doc(WORKSPACE_ID).delete());
  await assertFails(bob.collection("invites").doc(INVITE_CODE).delete());
  await assertFails(bob.collection("workspaces").doc(WORKSPACE_ID).collection("data").doc("folders").delete());

  // Owner deletes buckets + invite first, then workspace
  const subBatch = alice.batch();
  for (const bucket of ["folders", "albums", "flags"]) {
    subBatch.delete(alice.collection("workspaces").doc(WORKSPACE_ID).collection("data").doc(bucket));
  }
  subBatch.delete(alice.collection("invites").doc(INVITE_CODE));
  await assertSucceeds(subBatch.commit());
  await assertSucceeds(alice.collection("workspaces").doc(WORKSPACE_ID).delete());
});

test("Non-owner member can leave workspace and clear activeWorkspaceId; owner cannot self-remove", async () => {
  const testingRequire = createRequire(require.resolve("@firebase/rules-unit-testing"));
  const firebase = testingRequire("firebase/compat/app");
  testingRequire("firebase/compat/firestore");
  const FieldValue = firebase.firestore.FieldValue;
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = new Date(Date.now() - 5000);
    await db.collection("workspaces").doc(WORKSPACE_ID).set(workspacePayload(ALICE_UID, [ALICE_UID, BOB_UID], ts));
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      activeWorkspaceId: WORKSPACE_ID,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  // Owner cannot remove self via leave action
  await assertFails(
    alice.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [BOB_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Member leaves cleanly
  await assertSucceeds(
    bob.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ALICE_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Clearing activeWorkspaceId via FieldValue.delete() succeeds
  await assertSucceeds(
    bob.collection("users").doc(BOB_UID).update({
      activeWorkspaceId: FieldValue.delete(),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Folders bucket stores optional folderRole 'MUSIC' cleanly", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = new Date(Date.now() - 5000);
    const wsRef = db.collection("workspaces").doc(WORKSPACE_ID);
    await wsRef.set(workspacePayload(ALICE_UID, [ALICE_UID], ts));
    await wsRef.collection("data").doc("folders").set({
      entries: {},
      updatedBy: ALICE_UID,
      updatedAt: ts,
    });
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    alice.collection("workspaces").doc(WORKSPACE_ID).collection("data").doc("folders").update({
      "entries.folder_music_1": {
        label: "Family Classics",
        addedAtMs: Date.now(),
        addedBy: ALICE_UID,
        folderRole: "MUSIC",
      },
      updatedBy: ALICE_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Flags bucket stores family reactions and memory notes safely", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = new Date(Date.now() - 5000);
    const wsRef = db.collection("workspaces").doc(WORKSPACE_ID);
    await wsRef.set(workspacePayload(ALICE_UID, [ALICE_UID, BOB_UID], ts));
    await wsRef.collection("data").doc("flags").set({
      entries: {},
      updatedBy: ALICE_UID,
      updatedAt: ts,
    });
  });

  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const carol = testEnv.authenticatedContext(CAROL_UID).firestore();
  const flagsRef = bob.collection("workspaces").doc(WORKSPACE_ID).collection("data").doc("flags");

  await assertSucceeds(
    flagsRef.update({
      "entries.photo_001": {
        favorite: false,
        archived: false,
        trashed: false,
        reactions: { "❤️": 2, "😂": 1 },
        note: "Grandma's 70th birthday dinner!",
        noteAuthor: "Bob",
        noteUpdatedAtMs: Date.now(),
        updatedBy: BOB_UID,
      },
      updatedBy: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    carol.collection("workspaces").doc(WORKSPACE_ID).collection("data").doc("flags").update({
      "entries.photo_001": { note: "Unauthorized", updatedBy: CAROL_UID },
      updatedBy: CAROL_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});


