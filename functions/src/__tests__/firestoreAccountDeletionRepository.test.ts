import { FieldValue, Firestore } from "firebase-admin/firestore";
import { Auth } from "firebase-admin/auth";
import { FirestoreAccountDeletionRepository } from "../firestoreAccountDeletionRepository";
import { FakePlayBillingPort } from "../testUtils/fakePlayBillingPort";

type Data = Record<string, unknown>;

/** In-memory Firestore subset used by deleteCommunityData (gets, queries, batches). */
function communityStore() {
  const rows = new Map<string, Data>();

  const applyValue = (current: unknown, value: unknown): { deleteField: boolean; value?: unknown } => {
    if (value && typeof value === "object" && typeof (value as FieldValue).isEqual === "function") {
      const fieldValue = value as FieldValue;
      if (FieldValue.increment(-1).isEqual(fieldValue)) {
        return { deleteField: false, value: Number(current ?? 0) - 1 };
      }
      if (FieldValue.delete().isEqual(fieldValue)) {
        return { deleteField: true };
      }
      if (FieldValue.serverTimestamp().isEqual(fieldValue)) {
        return { deleteField: false, value: "SERVER_TIMESTAMP" };
      }
    }
    return { deleteField: false, value };
  };

  const ref = (path: string) => {
    const parts = path.split("/");
    const collectionPath = parts.slice(0, -1).join("/");
    const parentDocPath = parts.slice(0, -2).join("/");
    return {
      path,
      id: parts.at(-1) as string,
      parent: {
        path: collectionPath,
        parent: parentDocPath ? ref(parentDocPath) : null,
      },
      collection: (name: string) => collection(`${path}/${name}`),
      delete: async () => {
        rows.delete(path);
      },
      get: async () => snapshot(path),
    };
  };

  const snapshot = (path: string) => {
    const data = rows.get(path);
    return {
      id: path.split("/").at(-1) as string,
      ref: ref(path),
      exists: data !== undefined,
      data: () => data,
      get: (field: string) => data?.[field],
    };
  };

  const docsIn = (collectionPath: string) => {
    const prefix = `${collectionPath}/`;
    const depth = collectionPath.split("/").length + 1;
    return [...rows.keys()]
      .filter((path) => path.startsWith(prefix) && path.split("/").length === depth)
      .map((path) => snapshot(path));
  };

  const collection = (path: string) => ({
    path,
    doc: (id: string) => ref(`${path}/${id}`),
    get: async () => {
      const docs = docsIn(path);
      return { empty: docs.length === 0, docs, size: docs.length };
    },
    where: (field: string, _operator: string, value: unknown) => ({
      get: async () => {
        const docs = docsIn(path).filter((doc) => doc.get(field) === value);
        return { empty: docs.length === 0, docs, size: docs.length };
      },
    }),
  });

  let batchCommits = 0;
  const db = {
    collection: (name: string) => collection(name),
    batch: () => {
      const ops: Array<() => void> = [];
      return {
        delete: (documentRef: { path: string }) => {
          ops.push(() => {
            rows.delete(documentRef.path);
          });
        },
        update: (documentRef: { path: string }, data: Data) => {
          ops.push(() => {
            const current = { ...(rows.get(documentRef.path) ?? {}) };
            for (const [key, value] of Object.entries(data)) {
              const applied = applyValue(current[key], value);
              if (applied.deleteField) {
                delete current[key];
              } else {
                current[key] = applied.value;
              }
            }
            rows.set(documentRef.path, current);
          });
        },
        commit: async () => {
          batchCommits += 1;
          ops.forEach((op) => op());
        },
      };
    },
  };

  return {
    db: db as unknown as Firestore,
    rows,
    batchCommits: () => batchCommits,
    set: (path: string, data: Data) => {
      rows.set(path, data);
    },
  };
}

function deletionRepo(store: ReturnType<typeof communityStore>) {
  return new FirestoreAccountDeletionRepository(store.db, {} as Auth, new FakePlayBillingPort());
}

describe("FirestoreAccountDeletionRepository.deleteCommunityData", () => {
  it("removes participation, filed reports, and activity, and scrubs authored posts", async () => {
    const store = communityStore();
    store.set("communityPresence/alice", { focusId: "default_global_focus" });
    store.set("forumRateLimits/alice", { lastPostedAtMillis: 1 });
    store.set("users/alice/blockedUsers/troll", { blockedUsername: "troll" });
    store.set("communityFocus/default_global_focus", { status: "active", participantCount: 3 });
    store.set("communityFocus/solstice_vigil", { status: "active", participantCount: 1 });
    store.set("communityFocus/default_global_focus/participants/alice", {
      coarseRegion: "NA",
      category: "general",
    });
    store.set("communityFocus/default_global_focus/participants/bob", {
      coarseRegion: "EU",
      category: "general",
    });
    store.set("communityFocus/solstice_vigil/participants/alice", {
      coarseRegion: "NA",
      category: "moon",
    });
    store.set("communityActivity/default_global_focus_alice", { focusId: "default_global_focus", username: "moonweaver" });
    store.set("communityActivity/default_global_focus_bob", { focusId: "default_global_focus", username: "sage" });
    store.set("contentReports/forum_post_p1_alice", { reporterUid: "alice", note: "Please review this", targetId: "p1" });
    store.set("contentReports/forum_post_p2_bob", { reporterUid: "bob", note: "Bob's report", targetId: "p2" });
    store.set("forumPosts/own-post", {
      authorUid: "alice",
      authorUsername: "moonweaver",
      message: "A personal reflection",
      status: "active",
      reportCount: 1,
    });
    store.set("forumPosts/bobs-post", {
      authorUid: "bob",
      authorUsername: "sage",
      message: "Bob's words",
      status: "active",
    });

    await deletionRepo(store).deleteCommunityData("alice");

    expect(store.rows.has("communityPresence/alice")).toBe(false);
    expect(store.rows.has("forumRateLimits/alice")).toBe(false);
    expect(store.rows.has("users/alice/blockedUsers/troll")).toBe(false);
    expect(store.rows.has("communityFocus/default_global_focus/participants/alice")).toBe(false);
    expect(store.rows.has("communityFocus/solstice_vigil/participants/alice")).toBe(false);
    expect(store.rows.has("communityActivity/default_global_focus_alice")).toBe(false);
    expect(store.rows.has("contentReports/forum_post_p1_alice")).toBe(false);

    // Other members' records are left alone.
    expect(store.rows.has("communityFocus/default_global_focus/participants/bob")).toBe(true);
    expect(store.rows.has("communityActivity/default_global_focus_bob")).toBe(true);
    expect(store.rows.get("contentReports/forum_post_p2_bob")).toEqual({
      reporterUid: "bob",
      note: "Bob's report",
      targetId: "p2",
    });
    expect(store.rows.get("communityFocus/default_global_focus")?.participantCount).toBe(2);
    expect(store.rows.get("communityFocus/solstice_vigil")?.participantCount).toBe(0);

    expect(store.rows.get("forumPosts/own-post")).toMatchObject({
      status: "deleted",
      authorUsername: "deleted_member",
      message: "[removed]",
      reportCount: 1,
      deletedAt: "SERVER_TIMESTAMP",
    });
    expect(store.rows.get("forumPosts/own-post")).not.toHaveProperty("authorUid");
    expect(store.rows.get("forumPosts/bobs-post")).toEqual({
      authorUid: "bob",
      authorUsername: "sage",
      message: "Bob's words",
      status: "active",
    });
  });

  it("batches report deletes and participant updates under Firestore write limits", async () => {
    const store = communityStore();
    for (let index = 0; index < 401; index++) {
      store.set(`contentReports/forum_post_p${index}_alice`, { reporterUid: "alice", note: `note-${index}` });
    }
    for (let index = 0; index < 201; index++) {
      store.set(`communityFocus/focus_${index}`, { status: "active", participantCount: 2 });
      store.set(`communityFocus/focus_${index}/participants/alice`, { category: "general" });
    }
    // One extra focus the user never joined should not create a participant write.
    store.set("communityFocus/unjoined", { status: "active", participantCount: 4 });

    await deletionRepo(store).deleteCommunityData("alice");

    expect([...store.rows.keys()].filter((path) => path.startsWith("contentReports/"))).toHaveLength(0);
    expect([...store.rows.keys()].filter((path) => path.includes("/participants/alice"))).toHaveLength(0);
    expect(store.rows.get("communityFocus/unjoined")?.participantCount).toBe(4);
    expect(store.rows.get("communityFocus/focus_0")?.participantCount).toBe(1);
    // 401 reports => 2 delete batches; 201 activity deletes => 1 batch; 201 joined focuses => 2 write batches.
    expect(store.batchCommits()).toBe(5);
  });
});
