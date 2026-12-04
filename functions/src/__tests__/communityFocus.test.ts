import {
  getActiveCommunityFocus,
  InactiveCommunityFocusError,
  InvalidFocusIdError,
  joinCommunityFocus,
} from "../community/communityFocus";
import {
  heartbeatCommunityPresence,
  InvalidPresenceCoordinateError,
  leaveCommunityPresence,
} from "../community/communityPresence";
import { CURRENT_TERMS_VERSION, CURRENT_PRIVACY_VERSION } from "../policyVersions";
import { SubscriptionRequiredError } from "../contentRepositoryPort";
import { PolicyAcceptanceRequiredError } from "../acceptTerms";
import { Firestore, Timestamp, Transaction } from "firebase-admin/firestore";

describe("communityFocus & communityPresence unit tests", () => {
  const now = 1_765_000_000_000;
  const activeUser = {
    tier: "premium",
    username: "moonweaver",
    subscriptionExpiresAtMillis: now + 1_000_000,
    acceptedTermsVersion: CURRENT_TERMS_VERSION,
    acceptedPrivacyVersion: CURRENT_PRIVACY_VERSION,
    deletionInProgress: false,
  };

  test("joinCommunityFocus fails when user is not subscribed", async () => {
    const fakeFirestore = {
      collection: () => ({
        doc: () => ({
          collection: () => ({
            doc: () => ({}),
          }),
        }),
      }),
      runTransaction: async (cb: (tx: Transaction) => Promise<unknown>) => {
        return cb({
          get: async () => ({
            exists: true,
            data: () => ({ tier: "free" }),
          }),
        } as unknown as Transaction);
      },
    } as unknown as Firestore;

    await expect(
      joinCommunityFocus("uid-free", { focusId: "focus-1" }, fakeFirestore, now),
    ).rejects.toThrow(SubscriptionRequiredError);
  });

  test("joinCommunityFocus rejects stale policy versions", async () => {
    const fakeFirestore = {
      collection: () => ({
        doc: () => ({
          collection: () => ({ doc: () => ({}) }),
        }),
      }),
      runTransaction: async (cb: (tx: Transaction) => Promise<unknown>) =>
        cb({
          get: async () => ({
            exists: true,
            data: () => ({ ...activeUser, acceptedTermsVersion: CURRENT_TERMS_VERSION - 1 }),
          }),
        } as unknown as Transaction),
    } as unknown as Firestore;

    await expect(
      joinCommunityFocus("uid-stale", { focusId: "focus-1" }, fakeFirestore, now),
    ).rejects.toThrow(PolicyAcceptanceRequiredError);
  });

  test("joinCommunityFocus rejects malformed focusId", async () => {
    const fakeFirestore = {} as unknown as Firestore;
    await expect(
      joinCommunityFocus("uid-sub", { focusId: "../bad/id" }, fakeFirestore, now),
    ).rejects.toThrow(InvalidFocusIdError);
  });

  test("joinCommunityFocus increments participant count and writes sanitized activity once", async () => {
    const focusCount = 10;
    const setCalls: Array<{ ref: unknown; data: Record<string, unknown> }> = [];
    const fakeTx = {
      get: async (ref: { _type?: string }) => {
        if (ref._type === "user") {
          return { exists: true, data: () => activeUser };
        }
        if (ref._type === "focus") {
          return { exists: true, data: () => ({ status: "active", participantCount: focusCount }) };
        }
        if (ref._type === "participant") {
          return { exists: false };
        }
        return { exists: false };
      },
      set: jest.fn((ref: unknown, data: Record<string, unknown>) => {
        setCalls.push({ ref, data });
      }),
      update: jest.fn(),
    } as unknown as Transaction;

    const fakeFirestore = {
      collection: (col: string) => ({
        doc: (id: string) => {
          if (col === "users") return { _type: "user", id };
          if (col === "communityFocus") {
            return {
              _type: "focus",
              id,
              collection: () => ({ doc: (pId: string) => ({ _type: "participant", id: pId }) }),
            };
          }
          if (col === "communityActivity") return { _type: "activity", id };
          return { id };
        },
      }),
      runTransaction: async (cb: (tx: Transaction) => Promise<unknown>) => cb(fakeTx),
    } as unknown as Firestore;

    const res = await joinCommunityFocus("uid-sub", { focusId: "focus-1" }, fakeFirestore, now);
    expect(res.joined).toBe(true);
    expect(res.participantCount).toBe(11);
    expect(fakeTx.set).toHaveBeenCalledTimes(2);
    expect(setCalls[1].data.username).toBe("moonweaver");
    expect(setCalls[1].data.actionType).toBe("spark_ignited");
    expect(fakeTx.update).toHaveBeenCalledTimes(1);
  });

  test("joinCommunityFocus is idempotent when participant already joined", async () => {
    const fakeTx = {
      get: async (ref: { _type?: string }) => {
        if (ref._type === "user") return { exists: true, data: () => activeUser };
        if (ref._type === "focus") return { exists: true, data: () => ({ status: "active", participantCount: 15 }) };
        if (ref._type === "participant") return { exists: true, data: () => ({ joinedAt: Timestamp.fromMillis(now) }) };
        return { exists: false };
      },
      set: jest.fn(),
      update: jest.fn(),
    } as unknown as Transaction;

    const fakeFirestore = {
      collection: (col: string) => ({
        doc: (id: string) => {
          if (col === "users") return { _type: "user", id };
          if (col === "communityFocus") {
            return {
              _type: "focus",
              id,
              collection: () => ({ doc: (pId: string) => ({ _type: "participant", id: pId }) }),
            };
          }
          return { id };
        },
      }),
      runTransaction: async (cb: (tx: Transaction) => Promise<unknown>) => cb(fakeTx),
    } as unknown as Firestore;

    const res = await joinCommunityFocus("uid-sub", { focusId: "focus-1" }, fakeFirestore, now);
    expect(res).toEqual({ joined: false, focusId: "focus-1", participantCount: 15 });
    expect(fakeTx.set).not.toHaveBeenCalled();
    expect(fakeTx.update).not.toHaveBeenCalled();
  });

  test("getActiveCommunityFocus returns active=false gracefully when focus is absent or ended", async () => {
    const fakeFirestore = {
      collection: (col: string) => ({
        doc: () => ({
          get: async () => {
            if (col === "users") return { exists: true, data: () => activeUser };
            return { exists: false };
          },
          collection: () => ({
            doc: () => ({ get: async () => ({ exists: false }) }),
          }),
        }),
      }),
    } as unknown as Firestore;

    const res = await getActiveCommunityFocus("uid-sub", "default_global_focus", fakeFirestore, now);
    expect(res.active).toBe(false);
    expect(res.participantCount).toBe(0);
    expect(res.recentActivity).toEqual([]);
  });

  test("getActiveCommunityFocus returns operator focus metadata, join status, and recent activity", async () => {
    const fakeFirestore = {
      collection: (col: string) => {
        if (col === "communityActivity") {
          return {
            where: () => ({
              where: () => ({
                orderBy: () => ({
                  limit: () => ({
                    get: async () => ({
                      forEach: (fn: (d: { id: string; data: () => Record<string, unknown> }) => void) => {
                        fn({
                          id: "act-1",
                          data: () => ({
                            username: "sage_herbalist",
                            actionType: "spark_ignited",
                            createdAt: Timestamp.fromMillis(now - 5000),
                          }),
                        });
                      },
                    }),
                  }),
                }),
              }),
            }),
          };
        }
        return {
          doc: () => ({
            get: async () => {
              if (col === "users") return { exists: true, data: () => activeUser };
              return {
                exists: true,
                data: () => ({
                  status: "active",
                  title: "Solstice Quiet",
                  summary: "Shared seasonal reflection.",
                  participantCount: 42,
                }),
              };
            },
            collection: () => ({
              doc: () => ({ get: async () => ({ exists: true }) }),
            }),
          }),
        };
      },
    } as unknown as Firestore;

    const res = await getActiveCommunityFocus("uid-sub", "default_global_focus", fakeFirestore, now);
    expect(res).toEqual({
      focusId: "default_global_focus",
      active: true,
      title: "Solstice Quiet",
      summary: "Shared seasonal reflection.",
      participantCount: 42,
      hasJoined: true,
      recentActivity: [
        {
          id: "act-1",
          username: "sage_herbalist",
          actionType: "spark_ignited",
          createdAtMillis: now - 5000,
        },
      ],
    });
  });

  test("heartbeatCommunityPresence rejects unsubscribed user", async () => {
    const fakeFirestore = {
      collection: () => ({
        doc: () => ({
          get: async () => ({
            exists: true,
            data: () => ({ tier: "free" }),
          }),
        }),
      }),
    } as unknown as Firestore;

    await expect(
      heartbeatCommunityPresence("uid-free", { focusId: "focus-1" }, fakeFirestore, now),
    ).rejects.toThrow(SubscriptionRequiredError);
  });

  test("heartbeatCommunityPresence rejects out-of-range or non-finite coordinates", async () => {
    const fakeFirestore = {} as unknown as Firestore;
    await expect(
      heartbeatCommunityPresence("uid-sub", { focusId: "focus-1", latFraction: Number.NaN }, fakeFirestore, now),
    ).rejects.toThrow(InvalidPresenceCoordinateError);
    await expect(
      heartbeatCommunityPresence("uid-sub", { focusId: "focus-1", lngFraction: 2.5 }, fakeFirestore, now),
    ).rejects.toThrow(InvalidPresenceCoordinateError);
  });

  test("heartbeatCommunityPresence rejects inactive focus", async () => {
    const fakeFirestore = {
      collection: (col: string) => ({
        doc: () => ({
          get: async () => {
            if (col === "users") return { exists: true, data: () => activeUser };
            return { exists: true, data: () => ({ status: "ended" }) };
          },
        }),
      }),
    } as unknown as Firestore;

    await expect(
      heartbeatCommunityPresence("uid-sub", { focusId: "old-focus", latFraction: 0.25, lngFraction: -0.5 }, fakeFirestore, now),
    ).rejects.toThrow(InactiveCommunityFocusError);
  });

  test("heartbeatCommunityPresence rounds coordinates and returns active dots without PII", async () => {
    const setMock = jest.fn(async () => undefined);
    const activeDocs = [
      { data: () => ({ x: 0.35, y: -0.42 }) },
      { data: () => ({ x: null, y: null }) },
    ];
    const fakeFirestore = {
      collection: (col: string) => {
        if (col === "communityPresence") {
          return {
            doc: () => ({ set: setMock }),
            where: () => ({
              where: () => ({
                limit: () => ({
                  get: async () => ({
                    size: activeDocs.length,
                    forEach: (fn: (d: { data: () => Record<string, unknown> }) => void) => activeDocs.forEach(fn),
                  }),
                }),
              }),
            }),
          };
        }
        return {
          doc: () => ({
            get: async () => {
              if (col === "users") return { exists: true, data: () => activeUser };
              return { exists: true, data: () => ({ status: "active" }) };
            },
          }),
        };
      },
    } as unknown as Firestore;

    const res = await heartbeatCommunityPresence(
      "uid-sub",
      { focusId: "default_global_focus", latFraction: 0.3549, lngFraction: -0.4212 },
      fakeFirestore,
      now,
    );
    expect(setMock).toHaveBeenCalledWith(expect.objectContaining({
      focusId: "default_global_focus",
      x: 0.35,
      y: -0.42,
    }));
    expect(res).toEqual({
      registered: true,
      activePresenceCount: 2,
      sampleCapped: false,
      dots: [{ x: 0.35, y: -0.42 }],
    });
  });

  test("leaveCommunityPresence deletes the caller presence document", async () => {
    const deleteMock = jest.fn(async () => undefined);
    const fakeFirestore = {
      collection: () => ({
        doc: () => ({ delete: deleteMock }),
      }),
    } as unknown as Firestore;

    const res = await leaveCommunityPresence("uid-sub", fakeFirestore);
    expect(res).toEqual({ left: true });
    expect(deleteMock).toHaveBeenCalledTimes(1);
  });
});
