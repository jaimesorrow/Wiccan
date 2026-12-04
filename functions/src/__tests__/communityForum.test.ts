import {
  blockCommunityUserByPost,
  createForumPost,
  deleteOwnForumPost,
  DisallowedPostContentError,
  DuplicateReportError,
  EmptyPostMessageError,
  ForbiddenPostActionError,
  ForumPostNotFoundError,
  InvalidReportReasonError,
  listActiveForumPosts,
  PostMessageTooLongError,
  RateLimitExceededError,
  reportCommunityContent,
  SelfActionNotAllowedError,
  unblockCommunityUserByUsername,
} from "../community/communityForum";
import { CURRENT_PRIVACY_VERSION, CURRENT_TERMS_VERSION } from "../policyVersions";
import { SubscriptionRequiredError } from "../contentRepositoryPort";
import { Firestore, Timestamp, Transaction } from "firebase-admin/firestore";

describe("communityForum UGC safety & moderation unit tests", () => {
  const now = 1_765_100_000_000;
  const activeUser = {
    tier: "premium",
    username: "moonweaver",
    subscriptionExpiresAtMillis: now + 3_600_000,
    acceptedTermsVersion: CURRENT_TERMS_VERSION,
    acceptedPrivacyVersion: CURRENT_PRIVACY_VERSION,
    deletionInProgress: false,
  };

  function userDocMock(data: Record<string, unknown> | null) {
    return {
      get: async () => (data ? { exists: true, data: () => data } : { exists: false }),
      collection: () => ({
        doc: () => ({ set: jest.fn(async () => undefined) }),
        get: async () => ({ forEach: () => undefined }),
        where: () => ({ get: async () => ({ size: 0, docs: [] }) }),
      }),
    };
  }

  test("createForumPost rejects empty, overlong, and link-containing messages", async () => {
    const db = {} as unknown as Firestore;
    await expect(createForumPost("u1", { message: "   " }, db, now)).rejects.toThrow(EmptyPostMessageError);
    await expect(createForumPost("u1", { message: "a".repeat(501) }, db, now)).rejects.toThrow(PostMessageTooLongError);
    await expect(createForumPost("u1", { message: "Visit https://spam.example now" }, db, now)).rejects.toThrow(
      DisallowedPostContentError,
    );
  });

  test("createForumPost enforces per-user cooldown rate limit", async () => {
    const db = {
      collection: (col: string) => ({
        doc: () => {
          if (col === "users") return userDocMock(activeUser);
          return { id: "post-1", _col: col };
        },
      }),
      runTransaction: async (cb: (tx: Transaction) => Promise<unknown>) =>
        cb({
          get: async () => ({ exists: true, data: () => ({ lastPostedAtMillis: now - 5_000 }) }),
          set: jest.fn(),
        } as unknown as Transaction),
    } as unknown as Firestore;

    await expect(createForumPost("u1", { message: "Quiet candle evening." }, db, now)).rejects.toThrow(
      RateLimitExceededError,
    );
  });

  test("createForumPost creates post with server-derived username and updates rate limit", async () => {
    const txSet = jest.fn();
    const db = {
      collection: (col: string) => ({
        doc: () => {
          if (col === "users") return userDocMock(activeUser);
          return { id: "generated-post-id", _col: col };
        },
      }),
      runTransaction: async (cb: (tx: Transaction) => Promise<unknown>) =>
        cb({
          get: async () => ({ exists: false, data: () => undefined }),
          set: txSet,
        } as unknown as Transaction),
    } as unknown as Firestore;

    const record = await createForumPost("u1", { message: "  Peace under the waxing moon.  " }, db, now);
    expect(record).toEqual({
      id: "generated-post-id",
      authorUsername: "moonweaver",
      message: "Peace under the waxing moon.",
      createdAtMillis: now,
      isOwnPost: true,
    });
    expect(txSet).toHaveBeenCalledTimes(2);
  });

  test("listActiveForumPosts filters blocked authors, marks isOwnPost, and hides authorUid", async () => {
    const rows = [
      { id: "p1", data: () => ({ authorUid: "u1", authorUsername: "moonweaver", message: "Mine", createdAt: Timestamp.fromMillis(now - 1000) }) },
      { id: "p2", data: () => ({ authorUid: "u-blocked", authorUsername: "troll", message: "Hidden", createdAt: Timestamp.fromMillis(now - 2000) }) },
      { id: "p3", data: () => ({ authorUid: "u2", authorUsername: "sage", message: "Visible", createdAt: Timestamp.fromMillis(now - 3000) }) },
    ];
    const db = {
      collection: (col: string) => {
        if (col === "users") {
          return {
            doc: () => ({
              get: async () => ({ exists: true, data: () => activeUser }),
              collection: () => ({
                get: async () => ({
                  forEach: (fn: (d: { id: string }) => void) => fn({ id: "u-blocked" }),
                }),
              }),
            }),
          };
        }
        return {
          where: () => ({
            orderBy: () => ({
              limit: () => ({
                get: async () => ({
                  forEach: (fn: (d: typeof rows[number]) => void) => rows.forEach(fn),
                }),
              }),
            }),
          }),
        };
      },
    } as unknown as Firestore;

    const res = await listActiveForumPosts("u1", db, { limitCount: 10 }, now);
    expect(res.hasMore).toBe(false);
    expect(res.posts).toEqual([
      { id: "p1", authorUsername: "moonweaver", message: "Mine", createdAtMillis: now - 1000, isOwnPost: true },
      { id: "p3", authorUsername: "sage", message: "Visible", createdAtMillis: now - 3000, isOwnPost: false },
    ]);
    expect("authorUid" in res.posts[0]).toBe(false);
  });

  test("deleteOwnForumPost forbids deleting another user's post and scrubs own post text", async () => {
    const updateMock = jest.fn();
    let post = { authorUid: "other-user", status: "active", message: "Keep my words", authorUsername: "moonweaver", reportCount: 2 };
    const db = {
      collection: (col: string) => ({
        doc: () => (col === "users" ? userDocMock(activeUser) : { id: "post-1" }),
      }),
      runTransaction: async (cb: (tx: Transaction) => Promise<unknown>) =>
        cb({
          get: async () => ({ exists: true, data: () => post }),
          update: updateMock,
        } as unknown as Transaction),
    } as unknown as Firestore;

    await expect(deleteOwnForumPost("u1", "post-1", db, now)).rejects.toThrow(ForbiddenPostActionError);
    expect(updateMock).not.toHaveBeenCalled();

    post = { ...post, authorUid: "u1" };
    const res = await deleteOwnForumPost("u1", "post-1", db, now);
    expect(res).toEqual({ deleted: true, postId: "post-1" });
    expect(updateMock).toHaveBeenCalledWith(expect.anything(), {
      status: "deleted",
      authorUsername: "deleted_member",
      message: "[removed]",
      deletedAt: Timestamp.fromMillis(now),
    });
    expect(updateMock.mock.calls[0][1]).not.toHaveProperty("reportCount");
    expect(updateMock.mock.calls[0][1]).not.toHaveProperty("authorUid");
  });

  test("deleteOwnForumPost scrubs leftover text on an already-deleted post", async () => {
    const updateMock = jest.fn();
    const post = {
      authorUid: "u1",
      status: "deleted",
      message: "Old text that should not remain",
      authorUsername: "moonweaver",
      reportCount: 1,
      deletedAt: Timestamp.fromMillis(now - 1_000),
    };
    const db = {
      collection: (col: string) => ({
        doc: () => (col === "users" ? userDocMock(activeUser) : { id: "post-1" }),
      }),
      runTransaction: async (cb: (tx: Transaction) => Promise<unknown>) =>
        cb({
          get: async () => ({ exists: true, data: () => post }),
          update: updateMock,
        } as unknown as Transaction),
    } as unknown as Firestore;

    const res = await deleteOwnForumPost("u1", "post-1", db, now);
    expect(res).toEqual({ deleted: true, postId: "post-1" });
    expect(updateMock).toHaveBeenCalledWith(expect.anything(), {
      status: "deleted",
      authorUsername: "deleted_member",
      message: "[removed]",
    });
  });

  test("reportCommunityContent deduplicates reports and auto-quarantines at threshold 3", async () => {
    const txSet = jest.fn();
    const txUpdate = jest.fn();
    let existingReport = false;
    let currentReports = 2;

    const db = {
      collection: (col: string) => ({
        doc: (id?: string) => (col === "users" ? userDocMock(activeUser) : { _col: col, id: id ?? "mod-1" }),
      }),
      runTransaction: async (cb: (tx: Transaction) => Promise<unknown>) =>
        cb({
          get: async (ref: { _col?: string }) => {
            if (ref._col === "forumPosts") {
              return { exists: true, data: () => ({ authorUid: "u-other", status: "active", reportCount: currentReports }) };
            }
            return { exists: existingReport };
          },
          set: txSet,
          update: txUpdate,
        } as unknown as Transaction),
    } as unknown as Firestore;

    await expect(
      reportCommunityContent("u1", { targetType: "forum_post", targetId: "p1", reason: "invalid" }, db, now),
    ).rejects.toThrow(InvalidReportReasonError);

    const res = await reportCommunityContent(
      "u1",
      { targetType: "forum_post", targetId: "p1", reason: "harassment", note: "Abusive text" },
      db,
      now,
    );
    expect(res).toEqual({ reported: true, quarantined: true });
    expect(txUpdate).toHaveBeenCalledWith(expect.anything(), expect.objectContaining({ status: "quarantined" }));
    expect(txSet).toHaveBeenCalledTimes(2); // contentReports + moderationActions

    existingReport = true;
    currentReports = 3;
    await expect(
      reportCommunityContent("u1", { targetType: "forum_post", targetId: "p1", reason: "spam" }, db, now),
    ).rejects.toThrow(DuplicateReportError);
  });

  test("blockCommunityUserByPost rejects self-block, hides target UID, and records private block", async () => {
    const setBlock = jest.fn(async () => undefined);
    let authorUid = "u1";
    const db = {
      collection: (col: string) => ({
        doc: () => {
          if (col === "users") {
            return {
              get: async () => ({ exists: true, data: () => activeUser }),
              collection: () => ({
                doc: () => ({ set: setBlock }),
                where: () => ({
                  get: async () => ({
                    size: 1,
                    docs: [{ ref: { delete: jest.fn(async () => undefined) } }],
                  }),
                }),
              }),
            };
          }
          return {
            get: async () => (authorUid ? { exists: true, data: () => ({ authorUid, authorUsername: "other_user" }) } : { exists: false }),
          };
        },
      }),
    } as unknown as Firestore;

    await expect(blockCommunityUserByPost("u1", "p1", db, now)).rejects.toThrow(SelfActionNotAllowedError);

    authorUid = "";
    await expect(blockCommunityUserByPost("u1", "missing", db, now)).rejects.toThrow(ForumPostNotFoundError);

    authorUid = "u-other";
    const blocked = await blockCommunityUserByPost("u1", "p1", db, now);
    expect(blocked).toEqual({ blocked: true, blockedUsername: "other_user" });
    expect(setBlock).toHaveBeenCalledWith(expect.objectContaining({ blockedUsername: "other_user" }));

    const unblocked = await unblockCommunityUserByUsername("u1", "other_user", db, now);
    expect(unblocked).toEqual({ unblocked: true });
  });

  test("listActiveForumPosts fails closed for unsubscribed users", async () => {
    const db = {
      collection: () => ({ doc: () => userDocMock({ tier: "free" }) }),
    } as unknown as Firestore;
    await expect(listActiveForumPosts("u-free", db, 20, now)).rejects.toThrow(SubscriptionRequiredError);
  });
});
