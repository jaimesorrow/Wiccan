import { joinCommunityFocus } from "../community/communityFocus";
import { heartbeatCommunityPresence } from "../community/communityPresence";
import { CURRENT_TERMS_VERSION, CURRENT_PRIVACY_VERSION } from "../policyVersions";
import { SubscriptionRequiredError } from "../contentRepositoryPort";
import { Firestore, Transaction } from "firebase-admin/firestore";

describe("communityFocus & communityPresence unit tests", () => {
  const activeUser = {
    tier: "premium",
    subscriptionExpiresAtMillis: Date.now() + 1000000,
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
      joinCommunityFocus("uid-free", { focusId: "focus-1" }, fakeFirestore)
    ).rejects.toThrow(SubscriptionRequiredError);
  });

  test("joinCommunityFocus increments participant count for active subscriber", async () => {
    const focusCount = 10;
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

    const res = await joinCommunityFocus("uid-sub", { focusId: "focus-1" }, fakeFirestore);
    expect(res.joined).toBe(true);
    expect(res.participantCount).toBe(11);
    expect(fakeTx.set).toHaveBeenCalled();
    expect(fakeTx.update).toHaveBeenCalled();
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
      heartbeatCommunityPresence("uid-free", { focusId: "focus-1" }, fakeFirestore)
    ).rejects.toThrow(SubscriptionRequiredError);
  });
});
