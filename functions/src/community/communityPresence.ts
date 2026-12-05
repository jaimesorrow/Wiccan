import { Firestore, Timestamp } from "firebase-admin/firestore";
import { assertCurrentPoliciesAccepted } from "../acceptTerms";
import { hasSubscriptionAccess } from "../subscriptionAccess";
import { SubscriptionRequiredError } from "../contentRepositoryPort";
import { InactiveCommunityFocusError, parseFocusId } from "./communityFocus";

export interface HeartbeatPresenceInput {
  focusId: string;
  coarseRegion?: string;
  latFraction?: number; // Normalized -1..1 for coarse visual dot
  lngFraction?: number; // Normalized -1..1 for coarse visual dot
}

export interface EphemeralPresenceResult {
  registered: boolean;
  activePresenceCount: number;
  sampleCapped: boolean;
  dots: Array<{ x: number; y: number }>;
}

export class InvalidPresenceCoordinateError extends Error {
  constructor() {
    super("Presence coordinates must be finite values within [-1, 1].");
    this.name = "InvalidPresenceCoordinateError";
  }
}

const TTL_WINDOW_MILLIS = 3 * 60 * 1000; // 3 minutes TTL
const PRESENCE_SAMPLE_LIMIT = 200;

function parseCoarseCoordinate(value: unknown): number | null {
  if (value === undefined || value === null) {
    return null;
  }
  if (typeof value !== "number" || !Number.isFinite(value) || value < -1 || value > 1) {
    throw new InvalidPresenceCoordinateError();
  }
  return Math.round(value * 100) / 100;
}

/**
 * Updates an ephemeral presence record for community altar visualization.
 * Validates active focus and coordinate bounds, excludes expired leases even
 * before Firestore TTL deletes them, and returns coarse visual dots without PII.
 */
export async function heartbeatCommunityPresence(
  uid: string,
  input: HeartbeatPresenceInput,
  firestore: Firestore,
  nowMillis = Date.now(),
): Promise<EphemeralPresenceResult> {
  const focusId = parseFocusId(input.focusId);
  const roundedX = parseCoarseCoordinate(input.latFraction);
  const roundedY = parseCoarseCoordinate(input.lngFraction);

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

  const focusDoc = await firestore.collection("communityFocus").doc(focusId).get();
  if (!focusDoc.exists || focusDoc.data()?.status !== "active") {
    throw new InactiveCommunityFocusError(focusId);
  }

  const presenceRef = firestore.collection("communityPresence").doc(uid);
  const expiresAtMillis = nowMillis + TTL_WINDOW_MILLIS;

  await presenceRef.set({
    focusId,
    updatedAt: Timestamp.fromMillis(nowMillis),
    expiresAt: Timestamp.fromMillis(expiresAtMillis),
    x: roundedX,
    y: roundedY,
  });

  // Query recent active presence within TTL window (excludes expired rows immediately).
  const activeSnap = await firestore
    .collection("communityPresence")
    .where("focusId", "==", focusId)
    .where("expiresAt", ">", Timestamp.fromMillis(nowMillis))
    .limit(PRESENCE_SAMPLE_LIMIT)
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
    sampleCapped: activeSnap.size >= PRESENCE_SAMPLE_LIMIT,
    dots,
  };
}

/**
 * Promptly removes the caller's ephemeral presence lease when leaving the altar screen.
 */
export async function leaveCommunityPresence(
  uid: string,
  firestore: Firestore,
): Promise<{ left: boolean }> {
  await firestore.collection("communityPresence").doc(uid).delete();
  return { left: true };
}
