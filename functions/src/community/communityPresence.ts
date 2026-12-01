import { Firestore, Timestamp } from "firebase-admin/firestore";
import { assertCurrentPoliciesAccepted } from "../acceptTerms";
import { hasSubscriptionAccess } from "../subscriptionAccess";
import { SubscriptionRequiredError } from "../contentRepositoryPort";

export interface HeartbeatPresenceInput {
  focusId: string;
  coarseRegion?: string;
  latFraction?: number; // Normalized 0..1 for coarse visual dot
  lngFraction?: number; // Normalized 0..1 for coarse visual dot
}

export interface EphemeralPresenceResult {
  registered: boolean;
  activePresenceCount: number;
  dots: Array<{ x: number; y: number }>;
}

const TTL_WINDOW_MILLIS = 3 * 60 * 1000; // 3 minutes TTL

/**
 * Updates an ephemeral presence record for community altar visualization.
 * Returns randomized/coarse visual coordinate dots for aggregate display without exposing PII.
 */
export async function heartbeatCommunityPresence(
  uid: string,
  input: HeartbeatPresenceInput,
  firestore: Firestore,
  nowMillis = Date.now(),
): Promise<EphemeralPresenceResult> {
  const { focusId, latFraction, lngFraction } = input;
  if (!focusId || typeof focusId !== "string") {
    throw new Error("Invalid focusId provided.");
  }

  const userRef = firestore.collection("users").doc(uid);
  const userDoc = await userRef.get();
  if (!userDoc.exists) {
    throw new SubscriptionRequiredError();
  }
  const userData = userDoc.data();
  if (!hasSubscriptionAccess(userData, nowMillis)) {
    throw new SubscriptionRequiredError();
  }

  await assertCurrentPoliciesAccepted(uid, {
    getAcceptedPolicyVersions: async () => ({
      termsVersion: userData?.acceptedTermsVersion ?? 0,
      privacyVersion: userData?.acceptedPrivacyVersion ?? 0,
    }),
  });

  const presenceRef = firestore.collection("communityPresence").doc(uid);
  const expiresAtMillis = nowMillis + TTL_WINDOW_MILLIS;

  await presenceRef.set({
    focusId,
    updatedAt: Timestamp.fromMillis(nowMillis),
    expiresAt: Timestamp.fromMillis(expiresAtMillis),
    // Round coarse fractions to 2 decimal places to avoid fine-grained tracking
    x: typeof latFraction === "number" ? Math.round(latFraction * 100) / 100 : null,
    y: typeof lngFraction === "number" ? Math.round(lngFraction * 100) / 100 : null,
  });

  // Query recent active presence within TTL window
  const activeSnap = await firestore
    .collection("communityPresence")
    .where("focusId", "==", focusId)
    .where("expiresAt", ">", Timestamp.fromMillis(nowMillis))
    .limit(200)
    .get();

  const dots: Array<{ x: number; y: number }> = [];
  activeSnap.forEach((doc) => {
    const data = doc.data();
    if (typeof data.x === "number" && typeof data.y === "number") {
      dots.push({ x: data.x, y: data.y });
    }
  });

  return {
    registered: true,
    activePresenceCount: activeSnap.size,
    dots,
  };
}
