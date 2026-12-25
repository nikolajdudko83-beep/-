const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_mech_01";
const BOB_UID = "bob_mech_02";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function sampleProject(userId, ts) {
  return {
    userId,
    name: "V8 Turbo Engine",
    category: "ENGINE",
    description: "Eight-cylinder combustion assembly",
    parts: [
      { id: "p1", name: "Block", shape: "BOX", materialId: "steel_45", px: 0, py: 0, pz: 0 }
    ],
    connections: [
      { id: "c1", fromId: "p1", toId: "p2", type: "SHAFT" }
    ],
    partCount: 1,
    totalMassKg: 420.5,
    createdAt: ts,
    updatedAt: ts,
  };
}

function sampleMaterial(userId, ts) {
  return {
    userId,
    name: "AeroTi-X",
    category: "EXPERIMENTAL",
    density: 3200,
    yieldStrength: 1850,
    elasticity: 0.42,
    thermalConductivity: 45,
    electricalConductivity: 1200000,
    meltingPointC: 2450,
    metallic: 0.85,
    roughness: 0.2,
    colorHex: "#00E5FF",
    createdAt: ts,
    updatedAt: ts,
  };
}

function sampleProjectile(userId, ts) {
  return {
    userId,
    name: "AP-120 Titanium",
    shape: "AP",
    materialId: "titanium_ti64",
    caliberMm: 120,
    lengthMm: 620,
    velocityMs: 1650,
    spinRate: 12000,
    trailColorHex: "#FF9100",
    massKg: 18.4,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/projects`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").set(sampleProject(ALICE_UID, ts)));
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/customMaterials`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/projectiles`).get());
});

test("Owner can create, list, update, and delete projects; rejects extra fields and future timestamp", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/projects`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").set(sampleProject(ALICE_UID, created)));
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").update({
    name: "V8 Twin-Turbo",
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Immutable createdAt mutation rejected
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").update({
    createdAt: new Date(Date.now() - 500),
    updatedAt: new Date(Date.now() - 500),
  }));

  // Shadow field / @DocumentId `id` rejected
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_bad").set({
    ...sampleProject(ALICE_UID, created),
    id: "proj_bad",
  }));

  // Future timestamp rejected
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_future").set(
    sampleProject(ALICE_UID, new Date(Date.now() + 60000))
  ));

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").delete());
});

test("Cross-user access is strictly denied across all MECHLAB collections", async () => {
  const ts = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection(`users/${BOB_UID}/projects`).doc("bob_p").set(sampleProject(BOB_UID, ts));
    await db.collection(`users/${BOB_UID}/customMaterials`).doc("bob_m").set(sampleMaterial(BOB_UID, ts));
    await db.collection(`users/${BOB_UID}/projectiles`).doc("bob_s").set(sampleProjectile(BOB_UID, ts));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/projects`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/projects`).doc("bob_p").get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/projects`).doc("bob_p").update({ name: "Hijack", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceDb.collection(`users/${BOB_UID}/customMaterials`).doc("bob_m").get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/projectiles`).doc("bob_s").get());
});

test("Owner can CRUD custom materials and projectiles with strict validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/customMaterials`).doc("mat_1").set(sampleMaterial(ALICE_UID, ts)));
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/customMaterials`).doc("mat_bad").set({
    ...sampleMaterial(ALICE_UID, ts),
    colorHex: "not-a-color",
  }));

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/projectiles`).doc("prj_1").set(sampleProjectile(ALICE_UID, ts)));
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/projectiles`).doc("prj_bad").set({
    ...sampleProjectile(ALICE_UID, ts),
    shape: "INVALID_SHAPE",
  }));

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/customMaterials`).doc("mat_1").delete());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/projectiles`).doc("prj_1").delete());
});
