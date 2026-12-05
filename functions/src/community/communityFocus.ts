import { Firestore, FieldValue, Timestamp } from "firebase-admin/firestore";
import { assertCurrentPoliciesAccepted } from "../acceptTerms";
import { hasSubscriptionAccess } from "../subscriptionAccess";
import { SubscriptionRequiredError } from "../contentRepositoryPort";

const FOCUS_ID_PATTERN = /^[a-zA-Z0-9_-]{1,64}$/;
const ACTIVITY_TTL_MILLIS = 24 * 60 * 60 * 1000; // 24 hours

export interface JoinCommunityFocusInput {
  focusId: string;
  coarseRegion?: string;
  category?: string;
}

export interface JoinCommunityFocusResult {
  joined: boolean;
  focusId: string;
  participantCount: number;
}

export interface CommunityActivityItem {
  id: string;
  username: string;
  actionType: string;
  createdAtMillis: number;
}

export interface ActiveCommunityFocusResult {
  focusId: string;
  active: boolean;
  title: string;
  summary: string;
  participantCount: number;
  hasJoined: boolean;
  recentActivity: CommunityActivityItem[];
}

export class InvalidFocusIdError extends Error {
  constructor() {
    super("Invalid focusId provided.");
    this.name = "InvalidFocusIdError";
  }
}

export class InactiveCommunityFocusError extends Error {
  constructor(focusId: string) {
    super(`Community focus '${focusId}' is not active.`);
    this.name = "InactiveCommunityFocusError";
  }
}

export function parseFocusId(raw: unknown): string {
  if (typeof raw !== "string") {
    throw new InvalidFocusIdError();
  }
  const trimmed = raw.trim();
  if (!FOCUS_ID_PATTERN.test(trimmed)) {
    throw new InvalidFocusIdError();
  }
  return trimmed;
}

/**
 * Loads the active operator-configured community focus, the caller's join state,
 * and recent sanitized non-expired activity rows.
 */
export async function getActiveCommunityFocus(
  uid: string,
  rawFocusId: string,
  firestore: Firestore,
  nowMillis = Date.now(),
): Promise<ActiveCommunityFocusResult> {
  const focusId = parseFocusId(rawFocusId);

  const userDoc = await firestore.collection("users").doc(uid).get();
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

  const focusRef = firestore.collection("communityFocus").doc(focusId);
  const [focusDoc, participantDoc] = await Promise.all([
    focusRef.get(),
    focusRef.collection("participants").doc(uid).get(),
  ]);

  if (!focusDoc.exists || focusDoc.data()?.status !== "active") {
    return {
      focusId,
      active: false,
      title: "",
      summary: "",
      participantCount: 0,
      hasJoined: false,
      recentActivity: [],
    };
  }

  const focusData = focusDoc.data();
  const activitySnap = await firestore
    .collection("communityActivity")
    .where("focusId", "==", focusId)
    .where("expiresAt", ">", Timestamp.fromMillis(nowMillis))
    .orderBy("expiresAt", "desc")
    .limit(12)
    .get();

  const recentActivity: CommunityActivityItem[] = [];
  activitySnap.forEach((doc) => {
    const data = doc.data();
    recentActivity.push({
      id: doc.id,
      username: typeof data.username === "string" && data.username.trim()
        ? data.username.trim()
        : "coven_seeker",
      actionType: typeof data.actionType === "string" ? data.actionType : "spark_ignited",
      createdAtMillis: data.createdAt?.toMillis?.() ?? nowMillis,
    });
  });

  return {
    focusId,
    active: true,
    title: typeof focusData?.title === "string" ? focusData.title : "",
    summary: typeof focusData?.summary === "string" ? focusData.summary : "",
    participantCount: Math.max(0, Number(focusData?.participantCount ?? 0)),
    hasJoined: participantDoc.exists,
    recentActivity,
  };
}

/**
 * Idempotently joins an active community focus and increments participant count.
 * Requires an active subscriber with current accepted policies.
 */
export async function joinCommunityFocus(
  uid: string,
  input: JoinCommunityFocusInput,
  firestore: Firestore,
  nowMillis = Date.now(),
): Promise<JoinCommunityFocusResult> {
  const focusId = parseFocusId(input.focusId);
  const { coarseRegion, category } = input;

  const userRef = firestore.collection("users").doc(uid);
  const focusRef = firestore.collection("communityFocus").doc(focusId);
  const participantRef = focusRef.collection("participants").doc(uid);
  const activityRef = firestore.collection("communityActivity").doc(`${focusId}_${uid}`);

  return await firestore.runTransaction(async (tx) => {
    const userDoc = await tx.get(userRef);
    if (!userDoc.exists) {
      throw new SubscriptionRequiredError();
    }
    const userData = userDoc.data();
    if (!hasSubscriptionAccess(userData, nowMillis)) {
      throw new SubscriptionRequiredError();
    }

    // Policy check
    await assertCurrentPoliciesAccepted(uid, {
      getAcceptedPolicyVersions: async () => ({
        termsVersion: userData?.acceptedTermsVersion ?? 0,
        privacyVersion: userData?.acceptedPrivacyVersion ?? 0,
      }),
    });

    const focusDoc = await tx.get(focusRef);
    if (!focusDoc.exists || focusDoc.data()?.status !== "active") {
      throw new InactiveCommunityFocusError(focusId);
    }

    const participantDoc = await tx.get(participantRef);
    if (participantDoc.exists) {
      const currentCount = Number(focusDoc.data()?.participantCount ?? 1);
      return {
        joined: false,
        focusId,
        participantCount: currentCount,
      };
    }

    const username = typeof userData?.username === "string" && userData.username.trim()
      ? userData.username.trim()
      : "coven_seeker";

    // Idempotent creation
    tx.set(participantRef, {
      joinedAt: Timestamp.fromMillis(nowMillis),
      coarseRegion: typeof coarseRegion === "string" ? coarseRegion.trim().slice(0, 32) : null,
      category: typeof category === "string" && category.trim() ? category.trim().slice(0, 32) : "general",
    });

    // Sanitized server-generated activity row (no free text, no exact location, TTL-bounded).
    tx.set(activityRef, {
      focusId,
      username,
      actionType: "spark_ignited",
      createdAt: Timestamp.fromMillis(nowMillis),
      expiresAt: Timestamp.fromMillis(nowMillis + ACTIVITY_TTL_MILLIS),
    });

    tx.update(focusRef, {
      participantCount: FieldValue.increment(1),
      updatedAt: Timestamp.fromMillis(nowMillis),
    });

    const updatedCount = Number(focusDoc.data()?.participantCount ?? 0) + 1;
    return {
      joined: true,
      focusId,
      participantCount: updatedCount,
    };
  });
}
