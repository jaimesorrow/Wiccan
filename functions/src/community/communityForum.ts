import { Firestore, Timestamp } from "firebase-admin/firestore";
import { assertCurrentPoliciesAccepted } from "../acceptTerms";
import { hasSubscriptionAccess } from "../subscriptionAccess";
import { SubscriptionRequiredError } from "../contentRepositoryPort";

export interface CreateForumPostInput {
  message: string;
}

export interface ForumPostRecord {
  id: string;
  authorUsername: string;
  message: string;
  createdAtMillis: number;
}

export interface ListForumPostsResult {
  posts: ForumPostRecord[];
}

export class EmptyPostMessageError extends Error {
  constructor() {
    super("Forum post message cannot be empty or solely whitespace.");
    this.name = "EmptyPostMessageError";
  }
}

export class PostMessageTooLongError extends Error {
  constructor(maxLength = 500) {
    super(`Forum post message exceeds maximum length of ${maxLength} characters.`);
    this.name = "PostMessageTooLongError";
  }
}

/**
 * Creates a new community forum post authored by the user's concealed username.
 * Requires active subscriber entitlement and accepted policies.
 */
export async function createForumPost(
  uid: string,
  input: CreateForumPostInput,
  firestore: Firestore,
  nowMillis = Date.now(),
): Promise<ForumPostRecord> {
  const trimmed = (input.message || "").trim();
  if (!trimmed) {
    throw new EmptyPostMessageError();
  }
  if (trimmed.length > 500) {
    throw new PostMessageTooLongError(500);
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

  const username = typeof userData?.username === "string" && userData.username.trim()
    ? userData.username.trim()
    : "coven_seeker";

  const postsCol = firestore.collection("forumPosts");
  const postDocRef = postsCol.doc();

  await postDocRef.set({
    authorUid: uid,
    authorUsername: username,
    message: trimmed,
    status: "active",
    createdAt: Timestamp.fromMillis(nowMillis),
    reportCount: 0,
  });

  return {
    id: postDocRef.id,
    authorUsername: username,
    message: trimmed,
    createdAtMillis: nowMillis,
  };
}

/**
 * Retrieves the recent active forum posts.
 * Enforces subscription check and derives author username safely without exposing authorUid.
 */
export async function listActiveForumPosts(
  uid: string,
  firestore: Firestore,
  limitCount = 20,
  nowMillis = Date.now(),
): Promise<ListForumPostsResult> {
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

  const snap = await firestore
    .collection("forumPosts")
    .where("status", "==", "active")
    .orderBy("createdAt", "desc")
    .limit(limitCount)
    .get();

  const posts: ForumPostRecord[] = [];
  snap.forEach((doc) => {
    const data = doc.data();
    posts.push({
      id: doc.id,
      authorUsername: data.authorUsername || "coven_seeker",
      message: data.message || "",
      createdAtMillis: data.createdAt?.toMillis?.() ?? nowMillis,
    });
  });

  return { posts };
}
