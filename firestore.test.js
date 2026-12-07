const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated users cannot read or write any sync collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("synced_vehicles")
      .get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "a@example.com",
      displayName: "Alice",
      deviceName: "Pixel",
      vehicleCount: 1,
      recordCount: 0,
      schemaVersion: 5,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can create, read, and partially update user sync profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      deviceName: "Pixel 9",
      vehicleCount: 1,
      recordCount: 2,
      schemaVersion: 5,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      vehicleCount: 2,
      recordCount: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // List top-level users collection must fail
  await assertFails(aliceDb.collection("users").get());
});

test("Owner can write synced_vehicles and synced_records without @DocumentId id key", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("synced_vehicles")
      .doc("veh_1")
      .set({
        userId: ALICE_UID,
        localVehicleId: 1,
        manufacturer: "Toyota",
        model: "Camry",
        modelYear: 2023,
        assemblyCountry: "Japan",
        registrationPlate: "77-AA-777",
        fuelType: "petrol",
        transmission: "automatic",
        currentOdometerKm: 42000,
        odometerUpdatedAt: 1730000000000,
        currency: "AZN",
        archived: false,
        primaryVehicle: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("synced_vehicles")
      .get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("synced_records")
      .doc("rec_fuel_1")
      .set({
        userId: ALICE_UID,
        vehicleSyncId: "veh_1",
        recordType: "fuel",
        title: "SOCAR",
        timestampMillis: 1730000000000,
        payload: {
          odometerKm: 42000,
          liters: 45.5,
          pricePerLiter: 1.1,
          totalAmount: 50.05,
          currency: "AZN",
          fullTank: true,
        },
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject invalid @DocumentId field inside body
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("synced_records")
      .doc("rec_bad_id")
      .set({
        id: "rec_bad_id",
        userId: ALICE_UID,
        vehicleSyncId: "veh_1",
        recordType: "fuel",
        title: "Bad",
        timestampMillis: 1730000000000,
        payload: { liters: 10 },
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject future client timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("synced_records")
      .doc("rec_future")
      .set({
        userId: ALICE_UID,
        vehicleSyncId: "veh_1",
        recordType: "fuel",
        title: "Future",
        timestampMillis: 1730000000000,
        payload: { liters: 10 },
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );
});

test("Cross-user access to another user's synced data is denied", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("synced_vehicles")
      .doc("bob_car")
      .set({
        userId: BOB_UID,
        localVehicleId: 1,
        manufacturer: "BMW",
        model: "X5",
        modelYear: 2022,
        registrationPlate: "99-BB-999",
        fuelType: "petrol",
        transmission: "automatic",
        currentOdometerKm: 25000,
        odometerUpdatedAt: 1730000000000,
        currency: "USD",
        archived: false,
        primaryVehicle: true,
        createdAt: past,
        updatedAt: past,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("synced_vehicles")
      .doc("bob_car")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("synced_vehicles")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("synced_vehicles")
      .doc("bob_car")
      .delete()
  );
});

test("Owner can sync workshop, part_warranty, and fine_claim records", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  for (const [id, rType, vId] of [
    ["ws_1", "workshop", "global"],
    ["pw_1", "part_warranty", "veh_1"],
    ["fc_1", "fine_claim", "veh_1"],
    ["ir_1", "inspection_report", "veh_1"],
    ["vs_1", "vehicle_spec", "veh_1"],
  ]) {
    await assertSucceeds(
      aliceDb
        .collection("users")
        .doc(ALICE_UID)
        .collection("synced_records")
        .doc(id)
        .set({
          userId: ALICE_UID,
          vehicleSyncId: vId,
          recordType: rType,
          title: `Record ${id}`,
          timestampMillis: 1730000000000,
          payload: { notes: "ok" },
          createdAt: past,
          updatedAt: past,
        })
    );
  }
});

test("Shared garage creation, invite join, shared logs, leave, and delete enforce zero-trust rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieUid = "charlie_uid_789";
  const charlieDb = testEnv.authenticatedContext(charlieUid).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 5000);
  const garageId = "garage_test_1";
  const inviteCode = "INVITE88";

  // Unauthenticated cannot read invites or garages
  await assertFails(unauthDb.collection("garage_invites").doc(inviteCode).get());
  await assertFails(unauthDb.collection("shared_garages").doc(garageId).get());

  // Listing garage_invites is denied to prevent code enumeration
  await assertFails(aliceDb.collection("garage_invites").get());

  // Creating invite without matching getAfter(shared_garages) fails
  await assertFails(
    aliceDb.collection("garage_invites").doc(inviteCode).set({
      garageId,
      ownerId: ALICE_UID,
      garageName: "Family Garage",
      createdAt: past,
    })
  );

  // Spoofed owner or extra member on create must fail
  await assertFails(
    aliceDb.collection("shared_garages").doc("bad_garage").set({
      ownerId: ALICE_UID,
      name: "Spoof",
      inviteCode: "BADCODE1",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      createdAt: past,
      updatedAt: past,
    })
  );

  // Atomic batch creating shared_garage + garage_invite succeeds for owner
  const createBatch = aliceDb.batch();
  createBatch.set(aliceDb.collection("shared_garages").doc(garageId), {
    ownerId: ALICE_UID,
    name: "Family Garage",
    primaryVehicleSummary: "2023 Toyota Corolla",
    inviteCode,
    memberUids: [ALICE_UID],
    memberNames: { [ALICE_UID]: "Alice" },
    createdAt: past,
    updatedAt: past,
  });
  createBatch.set(aliceDb.collection("garage_invites").doc(inviteCode), {
    garageId,
    ownerId: ALICE_UID,
    garageName: "Family Garage",
    createdAt: past,
  });
  await assertSucceeds(createBatch.commit());

  // Non-member (Bob before joining) cannot read garage, unfiltered list, or logs
  await assertFails(bobDb.collection("shared_garages").get());
  await assertFails(bobDb.collection("shared_garages").doc(garageId).get());
  await assertFails(
    bobDb
      .collection("shared_garages")
      .doc(garageId)
      .collection("shared_logs")
      .get()
  );
  await assertFails(
    bobDb
      .collection("shared_garages")
      .doc(garageId)
      .collection("shared_logs")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Bob can get the invite by exact code and join atomically adding ONLY himself
  await assertSucceeds(bobDb.collection("garage_invites").doc(inviteCode).get());
  await assertFails(
    bobDb.collection("shared_garages").doc(garageId).update({
      memberUids: [ALICE_UID, BOB_UID, charlieUid],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob", [charlieUid]: "Charlie" },
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("shared_garages").doc(garageId).update({
      memberUids: [ALICE_UID, BOB_UID],
      [`memberNames.${BOB_UID}`]: "Bob",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob (now member) can read garage and create a shared log with exact memberUids
  await assertSucceeds(bobDb.collection("shared_garages").doc(garageId).get());
  await assertFails(
    bobDb
      .collection("shared_garages")
      .doc(garageId)
      .collection("shared_logs")
      .doc("log_spoof")
      .set({
        garageId,
        authorId: ALICE_UID,
        authorName: "Alice",
        memberUids: [ALICE_UID, BOB_UID],
        category: "fuel",
        title: "Spoof",
        currency: "AZN",
        createdAt: past,
        updatedAt: past,
      })
  );
  await assertSucceeds(
    bobDb
      .collection("shared_garages")
      .doc(garageId)
      .collection("shared_logs")
      .doc("log_1")
      .set({
        garageId,
        authorId: BOB_UID,
        authorName: "Bob",
        memberUids: [ALICE_UID, BOB_UID],
        category: "fuel",
        vehicleLabel: "2023 Toyota Corolla",
        title: "Full tank SOCAR",
        odometerKm: 42100,
        amount: 55.0,
        currency: "AZN",
        notes: "No issues",
        createdAt: past,
        updatedAt: past,
      })
  );

  // Alice lists shared logs filtered by memberUids
  await assertSucceeds(
    aliceDb
      .collection("shared_garages")
      .doc(garageId)
      .collection("shared_logs")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  // Charlie (non-member) still denied from logs
  await assertFails(
    charlieDb
      .collection("shared_garages")
      .doc(garageId)
      .collection("shared_logs")
      .doc("log_1")
      .get()
  );

  // Non-owner member (Bob) cannot delete the shared garage, but can leave it
  await assertFails(bobDb.collection("shared_garages").doc(garageId).delete());
  await assertSucceeds(
    bobDb.collection("shared_garages").doc(garageId).update({
      memberUids: [ALICE_UID],
      memberNames: { [ALICE_UID]: "Alice" },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner (Alice) can delete any log, invite, and the garage
  await assertSucceeds(
    aliceDb
      .collection("shared_garages")
      .doc(garageId)
      .collection("shared_logs")
      .doc("log_1")
      .delete()
  );
  await assertSucceeds(aliceDb.collection("garage_invites").doc(inviteCode).delete());
  await assertSucceeds(aliceDb.collection("shared_garages").doc(garageId).delete());
});

