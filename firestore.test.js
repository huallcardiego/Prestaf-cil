const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const MANAGER_A = "manager_alice";
const MANAGER_B = "manager_bob";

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

function pastTime(offsetMs = 1000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${MANAGER_A}/borrowers`).get());
  await assertFails(unauthDb.collection(`users/${MANAGER_A}/loans`).get());
  await assertFails(
    unauthDb.collection(`users/${MANAGER_A}/borrowers`).doc("b1").set({
      userId: MANAGER_A,
      fullName: "Maria Lopez",
      businessName: "Bodega La Esperanza",
      businessSector: "COMERCIO",
      phone: "999111222",
      monthlyRevenue: 3200,
      monthlyExpenses: 1800,
      yearsInBusiness: 3,
      hasGuarantor: true,
      createdAt: pastTime(2000),
      updatedAt: pastTime(2000),
    })
  );
});

test("Manager can create and partially update borrower, rejecting ghost/id fields and future timestamps", async () => {
  const dbA = testEnv.authenticatedContext(MANAGER_A).firestore();
  const created = pastTime(5000);

  await assertSucceeds(
    dbA.collection(`users/${MANAGER_A}/borrowers`).doc("b1").set({
      userId: MANAGER_A,
      fullName: "Carlos Mendoza",
      businessName: "Panadería El Sol",
      businessSector: "ALIMENTOS",
      phone: "+51987654321",
      documentIdNumber: "45678912",
      address: "Av. Central 123",
      monthlyRevenue: 4500.5,
      monthlyExpenses: 2200.0,
      yearsInBusiness: 4,
      hasGuarantor: true,
      notes: "Cliente puntual",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update of mutable fields succeeds
  await assertSucceeds(
    dbA.collection(`users/${MANAGER_A}/borrowers`).doc("b1").update({
      monthlyRevenue: 5000.0,
      notes: "Incrementó ventas",
      updatedAt: pastTime(500),
    })
  );

  // Reject changing immutable createdAt
  await assertFails(
    dbA.collection(`users/${MANAGER_A}/borrowers`).doc("b1").update({
      createdAt: pastTime(200),
      updatedAt: pastTime(200),
    })
  );

  // Reject @DocumentId 'id' inside document payload
  await assertFails(
    dbA.collection(`users/${MANAGER_A}/borrowers`).doc("b2").set({
      id: "b2",
      userId: MANAGER_A,
      fullName: "Ana Quispe",
      businessName: "Textiles Ana",
      businessSector: "MANUFACTURA",
      phone: "911222333",
      monthlyRevenue: 3000,
      monthlyExpenses: 1500,
      yearsInBusiness: 2,
      hasGuarantor: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    dbA.collection(`users/${MANAGER_A}/borrowers`).doc("b3").set({
      userId: MANAGER_A,
      fullName: "Ana Quispe",
      businessName: "Textiles Ana",
      businessSector: "MANUFACTURA",
      phone: "911222333",
      monthlyRevenue: 3000,
      monthlyExpenses: 1500,
      yearsInBusiness: 2,
      hasGuarantor: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );
});

test("Cross-user isolation prevents Manager B from reading or writing Manager A data", async () => {
  const dbA = testEnv.authenticatedContext(MANAGER_A).firestore();
  const dbB = testEnv.authenticatedContext(MANAGER_B).firestore();
  const created = pastTime(5000);

  await assertSucceeds(
    dbA.collection(`users/${MANAGER_A}/borrowers`).doc("b1").set({
      userId: MANAGER_A,
      fullName: "Rosa Díaz",
      businessName: "Frutería Rosa",
      businessSector: "ALIMENTOS",
      phone: "998877665",
      monthlyRevenue: 2800,
      monthlyExpenses: 1400,
      yearsInBusiness: 2,
      hasGuarantor: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(dbB.collection(`users/${MANAGER_A}/borrowers`).get());
  await assertFails(dbB.collection(`users/${MANAGER_A}/borrowers`).doc("b1").get());
  await assertFails(
    dbB.collection(`users/${MANAGER_A}/borrowers`).doc("b1").update({
      fullName: "Hijacked",
      updatedAt: pastTime(200),
    })
  );
});

test("Loan creation enforces existing borrower, payment updates loan, and PAGADO locks further edits", async () => {
  const dbA = testEnv.authenticatedContext(MANAGER_A).firestore();
  const now = Date.now();
  const created = pastTime(10000);

  // Orphan loan (missing borrower) fails
  await assertFails(
    dbA.collection(`users/${MANAGER_A}/loans`).doc("l_orphan").set({
      userId: MANAGER_A,
      borrowerId: "non_existent",
      borrowerName: "Ghost",
      businessName: "Ghost Shop",
      principalAmount: 1000,
      interestRatePercent: 10,
      frequency: "SEMANAL",
      termCount: 4,
      installmentAmount: 275,
      totalPayable: 1100,
      amountPaid: 0,
      paidInstallments: 0,
      disbursedAtMillis: now - 86400000,
      nextDueDateMillis: now + 86400000 * 6,
      status: "ACTIVO",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create borrower first
  await assertSucceeds(
    dbA.collection(`users/${MANAGER_A}/borrowers`).doc("b1").set({
      userId: MANAGER_A,
      fullName: "Pedro Ruiz",
      businessName: "Ferretería Ruiz",
      businessSector: "COMERCIO",
      phone: "987123456",
      monthlyRevenue: 6000,
      monthlyExpenses: 3200,
      yearsInBusiness: 5,
      hasGuarantor: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create loan linked to b1 succeeds
  await assertSucceeds(
    dbA.collection(`users/${MANAGER_A}/loans`).doc("l1").set({
      userId: MANAGER_A,
      borrowerId: "b1",
      borrowerName: "Pedro Ruiz",
      businessName: "Ferretería Ruiz",
      principalAmount: 1000,
      interestRatePercent: 10,
      frequency: "SEMANAL",
      termCount: 4,
      installmentAmount: 275,
      totalPayable: 1100,
      amountPaid: 0,
      paidInstallments: 0,
      disbursedAtMillis: now - 86400000,
      nextDueDateMillis: now + 86400000 * 6,
      purpose: "Inventario de herramientas",
      status: "ACTIVO",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create payment linked to l1 succeeds
  await assertSucceeds(
    dbA.collection(`users/${MANAGER_A}/payments`).doc("p1").set({
      userId: MANAGER_A,
      loanId: "l1",
      borrowerId: "b1",
      borrowerName: "Pedro Ruiz",
      installmentNumber: 1,
      amount: 1100,
      paymentMethod: "TRANSFERENCIA",
      paidOnTime: true,
      daysLate: 0,
      paidAtMillis: now - 1000,
      note: "Cancelación total anticipada",
      createdAt: pastTime(500),
      updatedAt: pastTime(500),
    })
  );

  // Mark loan PAGADO succeeds
  await assertSucceeds(
    dbA.collection(`users/${MANAGER_A}/loans`).doc("l1").update({
      amountPaid: 1100,
      paidInstallments: 4,
      status: "PAGADO",
      updatedAt: pastTime(300),
    })
  );

  // Terminal state lock: subsequent update on PAGADO loan fails
  await assertFails(
    dbA.collection(`users/${MANAGER_A}/loans`).doc("l1").update({
      status: "ACTIVO",
      updatedAt: pastTime(100),
    })
  );
});

test("Alerts collection supports create, list, and marking readFlag", async () => {
  const dbA = testEnv.authenticatedContext(MANAGER_A).firestore();
  const created = pastTime(2000);

  await assertSucceeds(
    dbA.collection(`users/${MANAGER_A}/alerts`).doc("a1").set({
      userId: MANAGER_A,
      loanId: "l1",
      borrowerId: "b1",
      borrowerName: "Pedro Ruiz",
      alertType: "PROXIMO_VENCIMIENTO",
      channel: "NOTIFICACION_PUSH",
      title: "Cuota próxima a vencer",
      message: "Pedro Ruiz tiene cuota de S/ 275 mañana.",
      readFlag: false,
      createdAtMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(dbA.collection(`users/${MANAGER_A}/alerts`).get());

  await assertSucceeds(
    dbA.collection(`users/${MANAGER_A}/alerts`).doc("a1").update({
      readFlag: true,
      updatedAt: pastTime(500),
    })
  );

  // Reject mutating alert title/message
  await assertFails(
    dbA.collection(`users/${MANAGER_A}/alerts`).doc("a1").update({
      title: "Tampered",
      updatedAt: pastTime(200),
    })
  );
});
