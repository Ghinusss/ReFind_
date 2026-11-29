const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");

initializeApp();
const db = getFirestore();
const WEB_API_KEY = defineSecret("FIREBASE_WEB_API_KEY");

function normalizeSchoolId(value) {
  return String(value || "").trim();
}

exports.registerSchoolId = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Please sign in first.");
  }

  const schoolId = normalizeSchoolId(request.data?.schoolId);
  const email = String(request.auth.token.email || "").toLowerCase();

  if (!/^\d{2}-\d{4}-\d{3}$/.test(schoolId)) {
    throw new HttpsError("invalid-argument", "Invalid School ID format.");
  }
  if (!/^[A-Z0-9._%+-]+@gmail\.com$/i.test(email)) {
    throw new HttpsError("failed-precondition", "A Gmail address is required.");
  }

  const ref = db.collection("schoolIdIndex").doc(schoolId);
  await db.runTransaction(async (tx) => {
    const existing = await tx.get(ref);
    if (existing.exists) {
      throw new HttpsError("already-exists", "This School ID is already registered.");
    }
    tx.create(ref, {
      uid: request.auth.uid,
      email,
      createdAt: FieldValue.serverTimestamp()
    });
  });

  return { registered: true };
});

exports.loginWithSchoolId = onCall({ secrets: [WEB_API_KEY] }, async (request) => {
  const schoolId = normalizeSchoolId(request.data?.schoolId);
  const password = String(request.data?.password || "");

  if (!/^\d{2}-\d{4}-\d{3}$/.test(schoolId) || !password) {
    throw new HttpsError("unauthenticated", "Invalid School ID or password.");
  }

  const ref = db.collection("schoolIdIndex").doc(schoolId);
  const snapshot = await ref.get();

  // Use the same error for unknown IDs and incorrect passwords.
  if (!snapshot.exists) {
    throw new HttpsError("unauthenticated", "Invalid School ID or password.");
  }

  const email = snapshot.get("email");
  const response = await fetch(
    `https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=${WEB_API_KEY.value()}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email, password, returnSecureToken: true })
    }
  );

  if (!response.ok) {
    throw new HttpsError("unauthenticated", "Invalid School ID or password.");
  }

  return await response.json();
});
