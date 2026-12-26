const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const { defineString } = require("firebase-functions/params");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { notificationsFor } = require("./notify");

// Must be the same database as firebase.json
const DATABASE = "ai-studio-android-timeboun-2e2aff75-b9f9-4318-8fba-56db78a9f186";
// Set this to your database location (Firebase console > Firestore)
const REGION = "us-central1";
const ownerEmail = defineString("OWNER_EMAIL");

initializeApp();
const db = () => getFirestore(DATABASE);

async function uidsForRoles(roles) {
  const snap = await db().collection("roles").where("active", "==", true).get();
  const uids = snap.docs.filter((d) => roles.includes(d.data().role)).map((d) => d.id);
  if (roles.includes("OWNER")) {
    try {
      uids.push((await getAuth().getUserByEmail(ownerEmail.value())).uid);
    } catch (e) {
      console.warn("Owner account not found");
    }
  }
  return uids;
}

exports.onDispatchChange = onDocumentWritten(
  { document: "dispatch_requests/{id}", database: DATABASE, region: REGION },
  async (event) => {
    const before = event.data.before.exists ? event.data.before.data() : null;
    const after = event.data.after.exists ? event.data.after.data() : null;
    for (const note of notificationsFor(before, after)) {
      const uids = [...new Set(note.uid ? [note.uid] : await uidsForRoles(note.roles))];
      await Promise.all(uids.map(async (uid) => {
        const ref = db().collection("device_tokens").doc(uid);
        const token = (await ref.get()).get("token");
        if (!token) return;
        try {
          await getMessaging().send({
            token,
            notification: { title: note.title, body: note.body },
            android: { priority: "high", notification: { channelId: "trips" } },
          });
        } catch (e) {
          if (e.code === "messaging/registration-token-not-registered") await ref.delete();
          else console.error("Push failed", e.code);
        }
      }));
    }
  }
);
