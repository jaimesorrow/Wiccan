import { Firestore, FieldValue, Timestamp } from "firebase-admin/firestore";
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
  isOwnPost: boolean;
}

export interface ListForumPostsOptions {
  limitCount?: number;
  beforeMillis?: number;
}

export interface ListForumPostsResult {
  posts: ForumPostRecord[];
  hasMore: boolean;
}

export type ReportReason = "harassment" | "hate_speech" | "spam" | "unsafe_advice" | "other";

export interface ReportCommunityContentInput {
  targetType: "forum_post";
  targetId: string;
  reason: string;
  note?: string;
}

export interface ReportCommunityContentResult {
  reported: boolean;
  quarantined: boolean;
}

const VALID_REPORT_REASONS = new Set<ReportReason>([
  "harassment",
  "hate_speech",
  "spam",
  "unsafe_advice",
  "other",
]);
const DOC_ID_PATTERN = /^[a-zA-Z0-9_-]{1,128}$/;
const URL_PATTERN = /(?:https?:\/\/|www\.)\S+/i;
const MAX_POST_LENGTH = 500;
const MAX_REPORT_NOTE_LENGTH = 280;
const POST_COOLDOWN_MILLIS = 15_000;
const QUARANTINE_REPORT_THRESHOLD = 3;

export class EmptyPostMessageError extends Error {
  constructor() {
    super("Forum post message cannot be empty or solely whitespace.");
    this.name = "EmptyPostMessageError";
  }
}

export class PostMessageTooLongError extends Error {
  constructor(maxLength = MAX_POST_LENGTH) {
    super(`Forum post message exceeds maximum length of ${maxLength} characters.`);
    this.name = "PostMessageTooLongError";
  }
}

export class DisallowedPostContentError extends Error {
  constructor() {
    super("External links are not permitted in Coven forum posts.");
    this.name = "DisallowedPostContentError";
  }
}

export class RateLimitExceededError extends Error {
  constructor() {
    super("Please wait a moment before posting again.");
    this.name = "RateLimitExceededError";
  }
}

export class ForumPostNotFoundError extends Error {
  constructor() {
    super("The requested forum post could not be found.");
    this.name = "ForumPostNotFoundError";
  }
}

export class ForbiddenPostActionError extends Error {
  constructor() {
    super("You can only remove your own forum posts.");
    this.name = "ForbiddenPostActionError";
  }
}

export class InvalidReportReasonError extends Error {
  constructor() {
    super("A valid report reason is required.");
    this.name = "InvalidReportReasonError";
  }
}

export class DuplicateReportError extends Error {
  constructor() {
    super("You have already reported this post.");
    this.name = "DuplicateReportError";
  }
}

export class SelfActionNotAllowedError extends Error {
  constructor(message: string) {
    super(message);
    this.name = "SelfActionNotAllowedError";
  }
}

function assertValidDocId(value: unknown, label: string): string {
  if (typeof value !== "string" || !DOC_ID_PATTERN.test(value.trim())) {
    throw new Error(`Invalid ${label} provided.`);
  }
  return value.trim();
}

async function requireEntitledCommunityMember(
  uid: string,
  firestore: Firestore,
  nowMillis: number,
): Promise<{ username: string }> {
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
  return { username };
}

/**
 * Creates a new community forum post authored by the user's concealed username.
 * Requires active subscriber entitlement, accepted policies, URL rejection, and cooldown rate-limiting.
 */
export async function createForumPost(
  uid: string,
  input: CreateForumPostInput,
  firestore: Firestore,
  nowMillis = Date.now(),
): Promise<ForumPostRecord> {
  const normalized = (input.message || "").normalize("NFKC").trim();
  if (!normalized) {
    throw new EmptyPostMessageError();
  }
  if (normalized.length > MAX_POST_LENGTH) {
    throw new PostMessageTooLongError(MAX_POST_LENGTH);
  }
  if (URL_PATTERN.test(normalized)) {
    throw new DisallowedPostContentError();
  }

  const { username } = await requireEntitledCommunityMember(uid, firestore, nowMillis);

  const rateLimitRef = firestore.collection("forumRateLimits").doc(uid);
  const postDocRef = firestore.collection("forumPosts").doc();

  await firestore.runTransaction(async (tx) => {
    const rateDoc = await tx.get(rateLimitRef);
    const lastPostedAtMillis = rateDoc.data()?.lastPostedAtMillis;
    if (typeof lastPostedAtMillis === "number" && nowMillis - lastPostedAtMillis < POST_COOLDOWN_MILLIS) {
      throw new RateLimitExceededError();
    }

    tx.set(rateLimitRef, {
      lastPostedAtMillis: nowMillis,
      updatedAt: Timestamp.fromMillis(nowMillis),
    });

    tx.set(postDocRef, {
      authorUid: uid,
      authorUsername: username,
      message: normalized,
      status: "active",
      createdAt: Timestamp.fromMillis(nowMillis),
      reportCount: 0,
    });
  });

  return {
    id: postDocRef.id,
    authorUsername: username,
    message: normalized,
    createdAtMillis: nowMillis,
    isOwnPost: true,
  };
}

/**
 * Retrieves recent active forum posts with cursor pagination, excluding any
 * authors the caller has blocked. Never exposes raw authorUid to clients.
 */
export async function listActiveForumPosts(
  uid: string,
  firestore: Firestore,
  optionsOrLimit: number | ListForumPostsOptions = 20,
  nowMillis = Date.now(),
): Promise<ListForumPostsResult> {
  await requireEntitledCommunityMember(uid, firestore, nowMillis);

  const options: ListForumPostsOptions = typeof optionsOrLimit === "number"
    ? { limitCount: optionsOrLimit }
    : optionsOrLimit;
  const clampedLimit = Math.min(50, Math.max(1, Math.floor(options.limitCount ?? 20)));

  const blockedSnap = await firestore
    .collection("users")
    .doc(uid)
    .collection("blockedUsers")
    .get();
  const blockedUids = new Set<string>();
  blockedSnap.forEach((doc) => blockedUids.add(doc.id));

  let query = firestore
    .collection("forumPosts")
    .where("status", "==", "active");

  if (typeof options.beforeMillis === "number" && Number.isFinite(options.beforeMillis) && options.beforeMillis > 0) {
    query = query.where("createdAt", "<", Timestamp.fromMillis(options.beforeMillis));
  }

  // Fetch slightly extra rows when users are blocked so the returned page stays full.
  const fetchLimit = Math.min(100, clampedLimit + blockedUids.size + 1);
  const snap = await query
    .orderBy("createdAt", "desc")
    .limit(fetchLimit)
    .get();

  const posts: ForumPostRecord[] = [];
  let hasMore = false;
  snap.forEach((doc) => {
    const data = doc.data();
    const authorUid = typeof data.authorUid === "string" ? data.authorUid : "";
    if (authorUid && blockedUids.has(authorUid)) {
      return;
    }
    if (posts.length >= clampedLimit) {
      hasMore = true;
      return;
    }
    posts.push({
      id: doc.id,
      authorUsername: typeof data.authorUsername === "string" && data.authorUsername.trim()
        ? data.authorUsername.trim()
        : "coven_seeker",
      message: typeof data.message === "string" ? data.message : "",
      createdAtMillis: data.createdAt?.toMillis?.() ?? nowMillis,
      isOwnPost: authorUid === uid,
    });
  });

  return { posts, hasMore };
}

/**
 * Soft-deletes the caller's own forum post. The document stays so thread
 * structure and moderation fields (reportCount, quarantine history) remain,
 * but user-authored text and the displayed username are replaced with placeholders.
 */
export async function deleteOwnForumPost(
  uid: string,
  rawPostId: string,
  firestore: Firestore,
  nowMillis = Date.now(),
): Promise<{ deleted: boolean; postId: string }> {
  const postId = assertValidDocId(rawPostId, "postId");
  await requireEntitledCommunityMember(uid, firestore, nowMillis);

  const postRef = firestore.collection("forumPosts").doc(postId);
  await firestore.runTransaction(async (tx) => {
    const postDoc = await tx.get(postRef);
    if (!postDoc.exists) {
      throw new ForumPostNotFoundError();
    }
    const data = postDoc.data();
    if (data?.authorUid !== uid) {
      throw new ForbiddenPostActionError();
    }
    const alreadyDeleted = data?.status === "deleted";
    const alreadyScrubbed = data?.message === "[removed]" && data?.authorUsername === "deleted_member";
    if (alreadyDeleted && alreadyScrubbed) {
      return;
    }
    const update: Record<string, unknown> = {
      status: "deleted",
      authorUsername: "deleted_member",
      message: "[removed]",
    };
    if (!alreadyDeleted) {
      update.deletedAt = Timestamp.fromMillis(nowMillis);
    }
    tx.update(postRef, update);
  });

  return { deleted: true, postId };
}

/**
 * Records a private, deduplicated UGC content report and automatically
 * quarantines a post once unique reporters reach the safety threshold.
 */
export async function reportCommunityContent(
  uid: string,
  input: ReportCommunityContentInput,
  firestore: Firestore,
  nowMillis = Date.now(),
): Promise<ReportCommunityContentResult> {
  if (input.targetType !== "forum_post") {
    throw new InvalidReportReasonError();
  }
  const targetId = assertValidDocId(input.targetId, "targetId");
  if (!VALID_REPORT_REASONS.has(input.reason as ReportReason)) {
    throw new InvalidReportReasonError();
  }
  const note = typeof input.note === "string"
    ? input.note.normalize("NFKC").trim().slice(0, MAX_REPORT_NOTE_LENGTH)
    : "";

  await requireEntitledCommunityMember(uid, firestore, nowMillis);

  const postRef = firestore.collection("forumPosts").doc(targetId);
  const reportRef = firestore.collection("contentReports").doc(`forum_post_${targetId}_${uid}`);

  return await firestore.runTransaction(async (tx) => {
    const [postDoc, existingReport] = await Promise.all([
      tx.get(postRef),
      tx.get(reportRef),
    ]);
    if (!postDoc.exists || postDoc.data()?.status === "deleted") {
      throw new ForumPostNotFoundError();
    }
    if (postDoc.data()?.authorUid === uid) {
      throw new SelfActionNotAllowedError("You cannot report your own post.");
    }
    if (existingReport.exists) {
      throw new DuplicateReportError();
    }

    const currentReports = Number(postDoc.data()?.reportCount ?? 0);
    const nextReports = currentReports + 1;
    const shouldQuarantine = nextReports >= QUARANTINE_REPORT_THRESHOLD && postDoc.data()?.status === "active";

    tx.set(reportRef, {
      reporterUid: uid,
      targetType: "forum_post",
      targetId,
      reason: input.reason,
      note: note || null,
      reviewStatus: "pending",
      createdAt: Timestamp.fromMillis(nowMillis),
    });

    const postUpdate: Record<string, unknown> = {
      reportCount: FieldValue.increment(1),
    };
    if (shouldQuarantine) {
      postUpdate.status = "quarantined";
      postUpdate.quarantinedAt = Timestamp.fromMillis(nowMillis);
    }
    tx.update(postRef, postUpdate);

    if (shouldQuarantine) {
      const actionRef = firestore.collection("moderationActions").doc();
      tx.set(actionRef, {
        action: "auto_quarantine",
        targetType: "forum_post",
        targetId,
        reportCount: nextReports,
        createdAt: Timestamp.fromMillis(nowMillis),
      });
    }

    return { reported: true, quarantined: shouldQuarantine };
  });
}

/**
 * Blocks the author of a forum post without ever revealing the author's UID to the client.
 */
export async function blockCommunityUserByPost(
  uid: string,
  rawPostId: string,
  firestore: Firestore,
  nowMillis = Date.now(),
): Promise<{ blocked: boolean; blockedUsername: string }> {
  const postId = assertValidDocId(rawPostId, "postId");
  await requireEntitledCommunityMember(uid, firestore, nowMillis);

  const postDoc = await firestore.collection("forumPosts").doc(postId).get();
  if (!postDoc.exists) {
    throw new ForumPostNotFoundError();
  }
  const data = postDoc.data();
  const targetUid = typeof data?.authorUid === "string" ? data.authorUid : "";
  if (!targetUid) {
    throw new ForumPostNotFoundError();
  }
  if (targetUid === uid) {
    throw new SelfActionNotAllowedError("You cannot block yourself.");
  }

  const blockedUsername = typeof data?.authorUsername === "string" && data.authorUsername.trim()
    ? data.authorUsername.trim()
    : "coven_seeker";

  await firestore
    .collection("users")
    .doc(uid)
    .collection("blockedUsers")
    .doc(targetUid)
    .set({
      blockedUsername,
      createdAt: Timestamp.fromMillis(nowMillis),
    });

  return { blocked: true, blockedUsername };
}

/**
 * Unblocks any previously blocked member matching the concealed username.
 */
export async function unblockCommunityUserByUsername(
  uid: string,
  rawUsername: string,
  firestore: Firestore,
  nowMillis = Date.now(),
): Promise<{ unblocked: boolean }> {
  const username = typeof rawUsername === "string" ? rawUsername.trim() : "";
  if (!username) {
    throw new Error("A username is required to unblock.");
  }
  await requireEntitledCommunityMember(uid, firestore, nowMillis);

  const snap = await firestore
    .collection("users")
    .doc(uid)
    .collection("blockedUsers")
    .where("blockedUsername", "==", username)
    .get();

  await Promise.all(snap.docs.map((doc) => doc.ref.delete()));
  return { unblocked: snap.size > 0 };
}
