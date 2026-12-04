import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { after, before, beforeEach, describe, it } from "node:test";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  orderBy,
  query,
  setDoc,
  updateDoc,
  where,
} from "firebase/firestore";

const OWNER = "owner";
const OTHER = "other";
const HISTORY_PATH = `userContentHistory/${OWNER}_2026-10-06`;
const CURRENT_POLICIES = { acceptedTermsVersion: 7, acceptedPrivacyVersion: 9 };
const ACTIVE_SUBSCRIBER = {
  tier: "premium",
  subscriptionExpiresAtMillis: Date.now() + 3_600_000,
  subscriptionState: "active",
  productId: "wiccan_premium_monthly",
  ...CURRENT_POLICIES,
};
const LEGACY_HISTORY = {
  userId: OWNER,
  contentId: "historical-lesson",
  deliveredDate: "2026-10-06",
  title: "A historically received lesson",
  type: "lesson",
  tradition: "Ancient Greek traditions",
  category: "MoonAndSeasonal",
};
let environment;

before(async () => {
  // initializeTestEnvironment requires the emulator and never connects to a
  // deployed database. The explicit demo project further guards the runner.
  environment = await initializeTestEnvironment({
    projectId: "demo-wiccan",
    firestore: {
      rules: await readFile(new URL("../firestore.rules", import.meta.url), "utf8"),
    },
  });
});

after(async () => {
  await environment?.cleanup();
});

beforeEach(async () => {
  await environment.clearFirestore();
  await environment.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await Promise.all([
      setDoc(doc(db, HISTORY_PATH), LEGACY_HISTORY),
      setDoc(doc(db, `userContentHistory/${OTHER}_2026-10-06`), {
        ...LEGACY_HISTORY,
        userId: OTHER,
        contentId: "another-users-lesson",
      }),
      setDoc(doc(db, `users/${OWNER}`), { ...ACTIVE_SUBSCRIBER }),
      setDoc(doc(db, `users/${OTHER}`), { ...ACTIVE_SUBSCRIBER }),
      setDoc(doc(db, "content/published-free"), { status: "published", tier: "free" }),
      setDoc(doc(db, "content/published-premium"), { status: "published", tier: "premium" }),
      setDoc(doc(db, "content/unreserved-published"), { status: "published", tier: "free" }),
      setDoc(doc(db, "content/draft"), { status: "draft", tier: "free" }),
      setDoc(doc(db, `userContentUsage/${OWNER}`), { revision: 1 }),
      setDoc(doc(db, `userContentUsage/${OWNER}/content/historical-lesson`), {
        deliveredDate: "2026-10-06",
      }),
      setDoc(doc(db, `userContentUsage/${OWNER}/content/published-free`), {
        deliveredDate: "2026-10-05",
      }),
      setDoc(doc(db, `userContentUsage/${OWNER}/content/published-premium`), {
        deliveredDate: "2026-10-04",
      }),
      setDoc(doc(db, `userContentUsage/${OWNER}/similarityGroups/group-hash`), {
        deliveredDate: "2026-10-06",
      }),
      setDoc(doc(db, "contentPublicationAudit/example"), { contentId: "published-free" }),
      setDoc(doc(db, "contentAgentState/scheduler"), { cursor: 3 }),
      setDoc(doc(db, "contentGenerationRuns/example"), { status: "completed" }),
      setDoc(doc(db, "contentOriginalityReservations/example"), { contentId: "published-free" }),
    ]);
  });
});

function ownerDb() {
  return environment.authenticatedContext(OWNER, { email_verified: true }).firestore();
}

describe("email verification gate", () => {
  it("blocks content and Grimoire reads for unverified accounts, even with an active tier", async () => {
    const unverified = environment.authenticatedContext(OWNER, { email_verified: false }).firestore();
    await assertFails(getDoc(doc(unverified, "content/published-free")));
    await assertFails(getDoc(doc(unverified, HISTORY_PATH)));
    await assertSucceeds(getDoc(doc(unverified, "users/" + OWNER)));
  });
});

describe("delivered-content history used by Grimoire", () => {
  it("keeps legacy history readable without new similarity metadata or renamed keys", async () => {
    const snapshot = await assertSucceeds(getDoc(doc(ownerDb(), HISTORY_PATH)));
    assert.deepEqual(snapshot.data(), LEGACY_HISTORY);
  });

  it("allows the owner's timeline query and preserves its delivered-date ordering", async () => {
    await environment.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), `userContentHistory/${OWNER}_2026-10-05`), {
        ...LEGACY_HISTORY,
        deliveredDate: "2026-10-05",
        contentId: "older-lesson",
      });
    });
    const snapshot = await assertSucceeds(getDocs(query(
      collection(ownerDb(), "userContentHistory"),
      where("userId", "==", OWNER),
      orderBy("deliveredDate", "desc"),
    )));
    assert.deepEqual(snapshot.docs.map((row) => row.data().contentId), [
      "historical-lesson",
      "older-lesson",
    ]);
  });

  it("rejects another user's and unauthenticated history reads", async () => {
    await assertFails(getDoc(doc(environment.authenticatedContext(OTHER).firestore(), HISTORY_PATH)));
    await assertFails(getDoc(doc(environment.unauthenticatedContext().firestore(), HISTORY_PATH)));
  });

  it("rejects collection queries that could expose another user's history", async () => {
    await assertFails(getDocs(collection(ownerDb(), "userContentHistory")));
    await assertFails(getDocs(query(
      collection(ownerDb(), "userContentHistory"),
      where("userId", "==", OTHER),
    )));
  });

  it("rejects fabricated daily assignments even when the owner and deterministic ID match", async () => {
    await assertFails(setDoc(doc(ownerDb(), `userContentHistory/${OWNER}_2026-10-07`), {
      ...LEGACY_HISTORY,
      deliveredDate: "2026-10-07",
      contentId: "client-picked-lesson",
    }));
  });

  it("rejects modifying or deleting delivery history to repeat a lesson", async () => {
    await assertFails(updateDoc(doc(ownerDb(), HISTORY_PATH), { contentId: "replacement" }));
    await assertFails(deleteDoc(doc(ownerDb(), HISTORY_PATH)));
  });
});

describe("verified server tier", () => {
  it("allows reading one's own profile and rejects another user's profile", async () => {
    const ownProfile = await assertSucceeds(getDoc(doc(ownerDb(), `users/${OWNER}`)));
    assert.equal(ownProfile.data().tier, "premium");
    assert.equal(ownProfile.data().subscriptionState, "active");
    assert.equal(ownProfile.data().productId, "wiccan_premium_monthly");
    await assertFails(getDoc(doc(ownerDb(), `users/${OTHER}`)));
  });

  it("rejects tier escalation, profile replacement and client profile creation", async () => {
    await assertFails(updateDoc(doc(ownerDb(), `users/${OWNER}`), { tier: "premium" }));
    await assertFails(updateDoc(doc(ownerDb(), `users/${OWNER}`), { subscriptionState: "active" }));
    await assertFails(updateDoc(doc(ownerDb(), `users/${OWNER}`), {
      productId: "wiccan_premium_yearly",
    }));
    await assertFails(setDoc(doc(ownerDb(), `users/${OWNER}`), { tier: "premium" }));
    await assertFails(setDoc(doc(environment.authenticatedContext("new-user").firestore(), "users/new-user"), {
      tier: "premium",
    }));
  });
});

describe("server-authoritative usage reservations", () => {
  for (const path of [
    `userContentUsage/${OWNER}`,
    `userContentUsage/${OWNER}/content/historical-lesson`,
    `userContentUsage/${OWNER}/similarityGroups/group-hash`,
  ]) {
    it(`rejects reads, writes and resets of ${path}`, async () => {
      const marker = doc(ownerDb(), path);
      await assertFails(getDoc(marker));
      await assertFails(setDoc(marker, { deliveredDate: "2026-10-07" }));
      await assertFails(deleteDoc(marker));
    });
  }

  it("rejects clients pre-reserving new content or similarity groups", async () => {
    await assertFails(setDoc(doc(ownerDb(), `userContentUsage/${OWNER}/content/new-lesson`), {
      deliveredDate: "2026-10-07",
    }));
    await assertFails(setDoc(doc(ownerDb(), `userContentUsage/${OWNER}/similarityGroups/new-group`), {
      deliveredDate: "2026-10-07",
    }));
  });
});

describe("publication audit isolation", () => {
  it("rejects all client reads and writes", async () => {
    const audit = doc(ownerDb(), "contentPublicationAudit/example");
    await assertFails(getDoc(audit));
    await assertFails(setDoc(audit, { contentId: "replacement" }));
    await assertFails(deleteDoc(audit));
    await assertFails(getDocs(collection(ownerDb(), "contentPublicationAudit")));
  });
});

describe("content agent isolation", () => {
  it("rejects all client access to generator state, run reports and reservations", async () => {
    for (const path of ["contentAgentState/scheduler", "contentGenerationRuns/example", "contentOriginalityReservations/example"]) {
      const ref = doc(ownerDb(), path);
      await assertFails(getDoc(ref));
      await assertFails(setDoc(ref, { cursor: 0 }));
      await assertFails(deleteDoc(ref));
      await assertFails(getDocs(collection(ownerDb(), path.split("/")[0])));
    }
  });
});

describe("delivered published-content read policy", () => {
  for (const fields of [
    { tier: "free", subscriptionExpiresAtMillis: Date.now() + 3_600_000 },
    { tier: "premium", subscriptionExpiresAtMillis: 0 },
    { tier: "premium" },
    { tier: "premium", subscriptionExpiresAtMillis: "2099" },
    { tier: "premium", subscriptionExpiresAtMillis: Date.now() + 3_600_000, deletionInProgress: true },
    { tier: "premium", subscriptionExpiresAtMillis: Date.now() + 3_600_000 },
    { ...ACTIVE_SUBSCRIBER, acceptedTermsVersion: 6 },
    { ...ACTIVE_SUBSCRIBER, acceptedPrivacyVersion: 6 },
  ]) {
    it(`blocks all lesson and history access for inactive profiles ${JSON.stringify(fields)}`, async () => {
      await environment.withSecurityRulesDisabled(async (context) => {
        await setDoc(doc(context.firestore(), `users/${OWNER}`), fields);
      });
      await assertFails(getDoc(doc(ownerDb(), "content/published-free")));
      await assertFails(getDoc(doc(ownerDb(), "content/published-premium")));
      await assertFails(getDoc(doc(ownerDb(), HISTORY_PATH)));
      await assertFails(getDocs(query(collection(ownerDb(), "userContentHistory"), where("userId", "==", OWNER))));
      await assertSucceeds(getDoc(doc(ownerDb(), `users/${OWNER}`)));
      await assertFails(updateDoc(doc(ownerDb(), `users/${OWNER}`), { subscriptionExpiresAtMillis: Date.now() + 3_600_000 }));
    });
  }

  it("allows subscribers delivered content regardless of the legacy content tier", async () => {
    await assertSucceeds(getDoc(doc(ownerDb(), "content/published-free")));
    await assertSucceeds(getDoc(doc(ownerDb(), "content/published-premium")));
  });

  it("rejects unreserved, anonymous and draft reads plus all client content writes", async () => {
    await assertFails(getDoc(doc(ownerDb(), "content/unreserved-published")));
    await assertFails(getDoc(doc(environment.unauthenticatedContext().firestore(), "content/published-free")));
    await assertFails(getDoc(doc(ownerDb(), "content/draft")));
    await assertFails(updateDoc(doc(ownerDb(), "content/published-free"), { status: "draft" }));
    await assertFails(setDoc(doc(ownerDb(), "content/client-created"), { status: "published", tier: "free" }));
  });
});

describe("policy v7/v9 acceptance", () => {
  async function setOwner(fields) {
    await environment.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), `users/${OWNER}`), fields);
    });
  }

  async function assertContentAndHistoryDenied() {
    await assertFails(getDoc(doc(ownerDb(), "content/published-free")));
    await assertFails(getDoc(doc(ownerDb(), "content/published-premium")));
    await assertFails(getDoc(doc(ownerDb(), HISTORY_PATH)));
    await assertSucceeds(getDoc(doc(ownerDb(), `users/${OWNER}`)));
  }

  it("allows content and history reads when terms are 7 and privacy are 9", async () => {
    await setOwner({ ...ACTIVE_SUBSCRIBER });
    await assertSucceeds(getDoc(doc(ownerDb(), "content/published-free")));
    await assertSucceeds(getDoc(doc(ownerDb(), "content/published-premium")));
    await assertSucceeds(getDoc(doc(ownerDb(), HISTORY_PATH)));
  });

  const rejected = [
    ["an older terms version", { ...ACTIVE_SUBSCRIBER, acceptedTermsVersion: 6 }],
    ["an older privacy version", { ...ACTIVE_SUBSCRIBER, acceptedPrivacyVersion: 7 }],
    ["a much older privacy version", { ...ACTIVE_SUBSCRIBER, acceptedPrivacyVersion: 5 }],
    ["both older versions", { ...ACTIVE_SUBSCRIBER, acceptedTermsVersion: 4, acceptedPrivacyVersion: 4 }],
    ["a future terms version", { ...ACTIVE_SUBSCRIBER, acceptedTermsVersion: 8 }],
    ["a future privacy version", { ...ACTIVE_SUBSCRIBER, acceptedPrivacyVersion: 10 }],
    ["a string terms version", { ...ACTIVE_SUBSCRIBER, acceptedTermsVersion: "7" }],
    ["a string privacy version", { ...ACTIVE_SUBSCRIBER, acceptedPrivacyVersion: "7" }],
    ["a boolean terms version", { ...ACTIVE_SUBSCRIBER, acceptedTermsVersion: true }],
    ["a non-integer terms version", { ...ACTIVE_SUBSCRIBER, acceptedTermsVersion: 7.5 }],
    ["missing policy versions", { tier: "premium", subscriptionExpiresAtMillis: Date.now() + 3_600_000 }],
    [
      "terms accepted without privacy",
      (({ acceptedPrivacyVersion, ...rest }) => rest)(ACTIVE_SUBSCRIBER),
    ],
  ];
  for (const [label, fields] of rejected) {
    it(`rejects ${label}`, async () => {
      await setOwner(fields);
      await assertContentAndHistoryDenied();
    });
  }

  it("rejects a client writing or forging policy acceptance on their profile", async () => {
    await assertFails(updateDoc(doc(ownerDb(), `users/${OWNER}`), {
      acceptedTermsVersion: 7,
      acceptedPrivacyVersion: 9,
    }));
    await setOwner({
      ...ACTIVE_SUBSCRIBER,
      acceptedTermsVersion: 5,
      acceptedPrivacyVersion: 5,
    });
    await assertFails(updateDoc(doc(ownerDb(), `users/${OWNER}`), { acceptedTermsVersion: 7 }));
    await assertFails(setDoc(doc(ownerDb(), `users/${OWNER}`), { ...ACTIVE_SUBSCRIBER }));
    await assertContentAndHistoryDenied();
  });
});

describe("Coven community & UGC rules isolation", () => {
  beforeEach(async () => {
    await environment.withSecurityRulesDisabled(async (context) => {
      const db = context.firestore();
      await Promise.all([
        setDoc(doc(db, "communityFocus/default_global_focus"), { status: "active", title: "Solstice Quiet", participantCount: 1 }),
        setDoc(doc(db, "communityFocus/ended_focus"), { status: "ended", title: "Ended Focus", participantCount: 5 }),
        setDoc(doc(db, `communityFocus/default_global_focus/participants/${OWNER}`), { joinedAt: Date.now() }),
        setDoc(doc(db, `communityFocus/default_global_focus/participants/${OTHER}`), { joinedAt: Date.now() }),
        setDoc(doc(db, `communityPresence/${OWNER}`), { focusId: "default_global_focus" }),
        setDoc(doc(db, "communityActivity/event-1"), { focusId: "default_global_focus", username: "moonweaver" }),
        setDoc(doc(db, "forumPosts/post-1"), { authorUid: OWNER, message: "Hello", status: "active" }),
        setDoc(doc(db, "forumPosts/post-1/replies/reply-1"), { authorUid: OTHER, message: "Hi" }),
        setDoc(doc(db, `users/${OWNER}/blockedUsers/${OTHER}`), { blockedUsername: "other" }),
        setDoc(doc(db, "contentReports/rep-1"), { reporterUid: OWNER, targetId: "post-1" }),
        setDoc(doc(db, "moderationActions/act-1"), { action: "auto_quarantine" }),
        setDoc(doc(db, `forumRateLimits/${OWNER}`), { lastPostedAtMillis: Date.now() }),
      ]);
    });
  });

  it("allows subscribed users to read active focus and own participant doc, but blocks writes and listing", async () => {
    await assertSucceeds(getDoc(doc(ownerDb(), "communityFocus/default_global_focus")));
    await assertSucceeds(getDoc(doc(ownerDb(), `communityFocus/default_global_focus/participants/${OWNER}`)));
    await assertFails(getDoc(doc(ownerDb(), "communityFocus/ended_focus")));
    await assertFails(getDoc(doc(ownerDb(), `communityFocus/default_global_focus/participants/${OTHER}`)));
    await assertFails(getDocs(collection(ownerDb(), "communityFocus")));
    await assertFails(updateDoc(doc(ownerDb(), "communityFocus/default_global_focus"), { participantCount: 999 }));
    await assertFails(setDoc(doc(ownerDb(), `communityFocus/default_global_focus/participants/${OWNER}`), { joinedAt: 0 }));
  });

  it("denies all direct client reads and writes to presence, activity, forum, blocks, reports, moderation, and rate limits", async () => {
    const lockedPaths = [
      `communityPresence/${OWNER}`,
      "communityActivity/event-1",
      "forumPosts/post-1",
      "forumPosts/post-1/replies/reply-1",
      `users/${OWNER}/blockedUsers/${OTHER}`,
      "contentReports/rep-1",
      "moderationActions/act-1",
      `forumRateLimits/${OWNER}`,
    ];
    for (const path of lockedPaths) {
      const ref = doc(ownerDb(), path);
      await assertFails(getDoc(ref));
      await assertFails(setDoc(ref, { forged: true }));
      await assertFails(deleteDoc(ref));
    }
    await assertFails(getDocs(collection(ownerDb(), "forumPosts")));
    await assertFails(getDocs(collection(ownerDb(), "communityPresence")));
    await assertFails(getDocs(collection(ownerDb(), "contentReports")));
  });
});

