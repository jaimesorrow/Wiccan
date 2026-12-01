import { Firestore, FieldValue, Timestamp } from "firebase-admin/firestore";
import { assertCurrentPoliciesAccepted } from "../acceptTerms";
import { hasSubscriptionAccess } from "../subscriptionAccess";
import { SubscriptionRequiredError } from "../contentRepositoryPort";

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

export class InactiveCommunityFocusError extends Error {
  constructor(focusId: string) {
    super(`Community focus '${focusId}' is not active.`);
    this.name = "InactiveCommunityFocusError";
  }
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
  const { focusId, coarseRegion, category } = input;
  if (!focusId || typeof focusId !== "string") {
    throw new Error("Invalid focusId provided.");
  }

  const userRef = firestore.collection("users").doc(uid);
  const focusRef = firestore.collection("communityFocus").doc(focusId);
  const participantRef = focusRef.collection("participants").doc(uid);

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

    // Idempotent creation
    tx.set(participantRef, {
      joinedAt: Timestamp.fromMillis(nowMillis),
      coarseRegion: typeof coarseRegion === "string" ? coarseRegion.slice(0, 32) : null,
      category: typeof category === "string" ? category.slice(0, 32) : "general",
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
