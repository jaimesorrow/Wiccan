import { initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { getAuth } from "firebase-admin/auth";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { onMessagePublished } from "firebase-functions/v2/pubsub";
import { auth as authV1 } from "firebase-functions/v1";
import * as logger from "firebase-functions/logger";
import { ContentPoolExhaustedError, DailyAssignmentUnavailableError, selectTodayContent } from "./getTodayContent";
import { FirestoreContentRepository } from "./firestoreContentRepository";
import { getUserLocalDate, resolveTimeZone } from "./dateUtils";
import { GooglePlayBillingRepository } from "./googlePlayBillingRepository";
import { FirestoreUserRepository } from "./firestoreUserRepository";
import { verifyPurchaseAndSyncTier, PurchaseVerificationError } from "./verifyPurchase";
import { recheckLapsedSubscriptions } from "./recheckLapsedSubscriptions";
import { FirestoreNotificationUserRepository } from "./firestoreNotificationUserRepository";
import { FirebaseFcmSender } from "./firebaseFcmSender";
import { sendDailyNotifications } from "./sendDailyNotifications";
import { getMessaging } from "firebase-admin/messaging";
import { FirestoreUserProfileRepository } from "./firestoreUserProfileRepository";
import { createUserProfileOnSignUp } from "./createUserProfile";
import { FirestoreAccountDeletionRepository } from "./firestoreAccountDeletionRepository";
import { deleteAccount } from "./deleteAccount";
import {
  acceptTerms as acceptTermsCore,
  assertCurrentPoliciesAccepted,
  PolicyAcceptanceRequiredError,
  StalePolicyVersionError,
} from "./acceptTerms";
import { FirestoreSubscriptionRecordRepository } from "./firestoreSubscriptionRecordRepository";
import { handleRtdnNotification, parseRtdnPurchaseToken } from "./handleRtdn";
import { FirestoreSystemConfigRepository } from "./firestoreSystemConfigRepository";
import { parseDeviceToken, parseProfileName, parseTimeZone, parseUsername } from "./callableInput";
import { UsernameRequiredError, UsernameTakenError } from "./usernameReservation";
import { SubscriptionRequiredError } from "./contentRepositoryPort";
import { defineSecret, defineString } from "firebase-functions/params";
import nodemailer from "nodemailer";
import { renderVerificationEmail } from "./verificationEmail";
import { runContentAgentCycle } from "./contentAgent";
import { FirestoreContentAgentStateRepository } from "./firestoreContentAgentStateRepository";
import { ClaudeDraftGenerator } from "./claudeDraftGenerator";
import { FirestoreContentAdminRepository } from "./firestoreContentAdminRepository";
import { loadContentSources } from "./contentSource";
import { loadSourcePassages } from "./sourcePassages";
import { sendTrialEndingReminders } from "./trialEndingReminders";
import { FirestoreTrialReminderRepository } from "./firestoreTrialReminderRepository";
import { canonicalizeLocale, optionalCanonicalizeLocale } from "./locale";

initializeApp();

// Firebase's Functions emulator cannot mint App Check tokens. Disable
// enforcement only when the emulator itself sets FUNCTIONS_EMULATOR=true;
// deployed environments never set it and therefore remain fail-closed.
const CALLABLE_OPTIONS = { enforceAppCheck: process.env.FUNCTIONS_EMULATOR !== "true" };

// Each Firebase environment must use its own registered Android application ID.
// Missing configuration fails closed on Play Billing operations.
function createBillingRepository(): GooglePlayBillingRepository {
  const packageName = process.env.ANDROID_PACKAGE_NAME;
  if (!packageName) {
    throw new Error("ANDROID_PACKAGE_NAME must be configured for this Firebase project.");
  }
  return new GooglePlayBillingRepository(packageName);
}

// The Pub/Sub topic Play Console's "Real-time developer notifications"
// setting must be pointed at (Monetization setup -> RTDN). This is an
// operational Play Console step, not something this code provisions.
const PLAY_RTDN_TOPIC = process.env.PLAY_RTDN_TOPIC ?? "play-rtdn";
const SMTP_URL = defineSecret("SMTP_URL");
const SMTP_FROM = defineString("SMTP_FROM", { default: "Wiccan <noreply@wiccan.app>" });
const VERIFICATION_EMAIL_COOLDOWN_MS = 60_000;
// Bound by name to generateContentDraftsJob alone. Deliberately not a
// defineSecret() param: a module-level param is a *global* deploy requirement
// (firebase-tools resolves it for every deploy, even --only), which blocked
// every other function until the secret existed. The Anthropic SDK reads
// process.env.ANTHROPIC_API_KEY, which Cloud Functions injects for this one function.
const ANTHROPIC_API_KEY_SECRET = "ANTHROPIC_API_KEY";

/**
 * Callable: generates a single-use Firebase verification action and delivers
 * Wiccan's branded message. The address always comes from the authenticated
 * user record; callers cannot select a recipient or use this as an open relay.
 */
export const sendVerificationEmail = onCall(
  { ...CALLABLE_OPTIONS, secrets: [SMTP_URL] },
  async (request) => {
    const uid = request.auth?.uid;
    if (!uid) {
      throw new HttpsError("unauthenticated", "Sign-in is required to request a verification email.");
    }

    const user = await getAuth().getUser(uid);
    if (!user.email) {
      throw new HttpsError("failed-precondition", "This account has no email address.");
    }
    if (user.emailVerified) {
      return { sent: false, alreadyVerified: true };
    }

    const now = Date.now();
    const reservation = getFirestore().collection("emailVerificationRequests").doc(uid);
    await getFirestore().runTransaction(async (transaction) => {
      const snapshot = await transaction.get(reservation);
      const lastSentAtMillis = snapshot.get("lastSentAtMillis");
      if (typeof lastSentAtMillis === "number" &&
          now - lastSentAtMillis < VERIFICATION_EMAIL_COOLDOWN_MS) {
        throw new HttpsError("resource-exhausted", "Please wait before requesting another verification email.");
      }
      transaction.set(reservation, { lastSentAtMillis: now });
    });

    const verificationLink = await getAuth().generateEmailVerificationLink(user.email);
    const message = renderVerificationEmail(verificationLink, user.displayName, canonicalizeLocale(request.data?.locale));

    if (process.env.FUNCTIONS_EMULATOR === "true") {
      logger.info("Wiccan verification email preview", {
        uid,
        to: user.email,
        subject: message.subject,
        verificationLink,
      });
      return { sent: true, devVerificationLink: verificationLink };
    }

    try {
      const transport = nodemailer.createTransport(SMTP_URL.value());
      await transport.sendMail({
        from: SMTP_FROM.value(),
        to: user.email,
        subject: message.subject,
        text: message.text,
        html: message.html,
      });
      return { sent: true };
    } catch (err) {
      logger.error("sendVerificationEmail delivery failed", { uid, error: (err as Error).message });
      throw new HttpsError("unavailable", "The verification email could not be sent. Please try again.");
    }
  },
);

/**
 * Callable: returns the caller's content for today, selecting and
 * recording it server-side if this is their first call of the day. The
 * uid always comes from the verified auth context, never from client
 * input, so a client cannot request (or game) another user's history.
 * App Check-enforced: only the real, attested Android client may call this.
 */
export const getTodayContent = onCall(CALLABLE_OPTIONS, async (request) => {
  const now = new Date();
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign-in is required to fetch today's content.");
  }

  if (request.auth?.token.email_verified !== true) {
    throw new HttpsError("permission-denied", "Verify your email before accessing Wiccan content.");
  }

  // Devices provide their IANA time zone, never a date, user ID, or tier.
  // This also makes a new user's first request local-date correct before
  // asynchronous notification registration has stored a profile zone.
  const requestedTimeZone = request.data?.timezone;
  if (requestedTimeZone !== undefined &&
      parseTimeZone(requestedTimeZone) === null) {
    throw new HttpsError("invalid-argument", "timezone must be a valid IANA time zone or UTC offset.");
  }

  try {
    const systemConfig = new FirestoreSystemConfigRepository(getFirestore());
    if (!(await systemConfig.getConfig()).dailyContentEnabled) {
      throw new HttpsError("unavailable", "Daily content is temporarily unavailable.");
    }

    // Server-side half of the onboarding agreement gate: no content until the
    // current Terms and Privacy versions are recorded as accepted.
    await assertCurrentPoliciesAccepted(uid, new FirestoreUserProfileRepository(getFirestore()));

    const repo = new FirestoreContentRepository(getFirestore());
    const timezone = resolveTimeZone(requestedTimeZone ?? await repo.getUserTimeZone(uid));
    const deliveredDate = getUserLocalDate(timezone, now);
    const content = await selectTodayContent(uid, deliveredDate, repo);
    let potionSafetyDisclosure: string | undefined;
    if (content.requiresPotionDisclosure) {
      const disclosures = await getFirestore().collection("settings").doc("disclosures").get();
      const configured = disclosures.get("potionSafetyDisclosure");
      if (typeof configured !== "string" || !configured.trim()) {
        throw new Error("Required potionSafetyDisclosure is not configured.");
      }
      potionSafetyDisclosure = configured;
    }
    return { ...content, ...(potionSafetyDisclosure ? { potionSafetyDisclosure } : {}), deliveredDate, timezone };
  } catch (err) {
    if (err instanceof HttpsError) {
      throw err;
    }
    if (err instanceof PolicyAcceptanceRequiredError) {
      throw new HttpsError("failed-precondition", err.message, { reason: "POLICY_ACCEPTANCE_REQUIRED" });
    }
    if (err instanceof ContentPoolExhaustedError) {
      throw new HttpsError("resource-exhausted", "No new lessons remain. Your previous lessons are available in Grimoire.", {
        reason: "NO_NEW_CONTENT",
      });
    }
    if (err instanceof SubscriptionRequiredError) {
      throw new HttpsError("permission-denied", err.message, { reason: "SUBSCRIPTION_REQUIRED" });
    }
    if (err instanceof DailyAssignmentUnavailableError) {
      throw new HttpsError("failed-precondition", "Today's assigned lesson is unavailable. Your Grimoire history has been preserved.", {
        reason: "ASSIGNED_CONTENT_UNAVAILABLE",
      });
    }
    logger.error("getTodayContent failed", { uid, error: (err as Error).message });
    throw new HttpsError("internal", "Could not select today's content.");
  }
});

/**
 * Callable: verifies a Play purchase token server-side and syncs
 * `users/{uid}.tier`. Like getTodayContent, uid comes only from the
 * verified auth context — a client can never verify a purchase for, or
 * report a tier on behalf of, another user. App Check-enforced.
 */
export const verifyPurchase = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign-in is required to verify a purchase.");
  }

  const purchaseToken = request.data?.purchaseToken;
  const productId = request.data?.productId;
  if (typeof purchaseToken !== "string" || !purchaseToken.trim() || purchaseToken.length > 4096 ||
    typeof productId !== "string" || !productId.trim() || productId.length > 256) {
    throw new HttpsError("invalid-argument", "purchaseToken and productId are required.");
  }

  try {
    const billing = createBillingRepository();
    const users = new FirestoreUserRepository(getFirestore());
    const subscriptions = new FirestoreSubscriptionRecordRepository(getFirestore());
    const tier = await verifyPurchaseAndSyncTier(uid, purchaseToken, productId, billing, users, subscriptions);
    return { tier };
  } catch (err) {
    if (err instanceof PurchaseVerificationError) {
      throw new HttpsError("failed-precondition", err.message);
    }
    logger.error("verifyPurchase failed", { uid, error: (err as Error).message });
    throw new HttpsError("internal", "Could not verify purchase.");
  }
});

/**
 * Daily job: re-verifies every user currently marked premium and
 * downgrades any whose subscription has lapsed since their last check —
 * subscriptions can expire without any app-side event firing. `onSchedule`
 * provisions its own Cloud Scheduler job on deploy; no separate manual
 * setup is needed beyond `firebase deploy`.
 */
export const recheckLapsedSubscriptionsJob = onSchedule("every day 03:00", async () => {
  const billing = createBillingRepository();
  const users = new FirestoreUserRepository(getFirestore());
  const subscriptions = new FirestoreSubscriptionRecordRepository(getFirestore());
  const summary = await recheckLapsedSubscriptions(billing, users, subscriptions);
  logger.info("recheckLapsedSubscriptions complete", summary);
});

/**
 * Pub/Sub-triggered: handles a Google Play Real-Time Developer
 * Notification for a subscription lifecycle event (renewal,
 * cancellation, recovery, price change, etc). Keeps `users/{uid}.tier`
 * and the `subscriptions/{uid}` audit record current as events happen,
 * rather than waiting for the next daily reconciliation pass.
 *
 * Requires Play Console's Monetization setup -> "Real-time developer
 * notifications" to be pointed at this Pub/Sub topic
 * (`PLAY_RTDN_TOPIC`/"play-rtdn"), and that topic to grant the Play
 * publisher service account permission to publish to it - both
 * operational Play Console/Cloud IAM steps this code cannot perform on
 * its own. Daily reconciliation (`recheckLapsedSubscriptionsJob`) remains
 * as a backup for any notification that is missed or delayed.
 */
export const handlePlayRtdn = onMessagePublished({ topic: PLAY_RTDN_TOPIC, retry: true }, async (event) => {
  const messageData = event.data.message.data;
  if (!messageData) {
    return;
  }

  const packageName = process.env.ANDROID_PACKAGE_NAME;
  if (!packageName) throw new Error("ANDROID_PACKAGE_NAME must be configured for RTDN processing.");
  const purchaseToken = parseRtdnPurchaseToken(messageData, packageName);
  if (!purchaseToken) {
    // Not a subscription notification (e.g. a one-time-product or test
    // notification also delivered through this topic) - nothing to do.
    return;
  }

  try {
    const billing = createBillingRepository();
    const users = new FirestoreUserRepository(getFirestore());
    const subscriptions = new FirestoreSubscriptionRecordRepository(getFirestore());
    const result = await handleRtdnNotification(purchaseToken, billing, users, subscriptions);
    logger.info("handlePlayRtdn processed", { result });
  } catch (err) {
    logger.error("handlePlayRtdn failed", { error: (err as Error).message });
    // Throw so Pub/Sub marks this delivery as failed and retries transient
    // Play/Firestore errors instead of silently losing an entitlement update.
    throw err;
  }
});

/**
 * Callable: registers the caller's current device (its FCM token and,
 * optionally, its time zone) as one entry in `users/{uid}/devices`.
 * A user may have any number of registered devices at once - phone,
 * tablet, etc. - each addressed independently, so signing in on a second
 * device never displaces the first. `users/{uid}/devices` has no client
 * write access in Firestore rules, so this is the only way either value
 * gets there — uid comes from the verified auth context, same as every
 * other callable here. App Check-enforced, per the final security state:
 * device registration is a protected profile mutation.
 */
export const registerDeviceToken = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign-in is required to register a device token.");
  }
  const expectedUid = request.data?.expectedUid;
  if (expectedUid !== undefined && expectedUid !== uid) {
    throw new HttpsError("permission-denied", "The signed-in account has changed.");
  }

  const token = parseDeviceToken(request.data?.token);
  if (!token) {
    throw new HttpsError("invalid-argument", "token must be a valid bounded FCM registration token.");
  }
  const requestedTimeZone = request.data?.timeZone;
  const timeZone = requestedTimeZone === undefined ? undefined : parseTimeZone(requestedTimeZone);
  if (requestedTimeZone !== undefined && !timeZone) {
    throw new HttpsError("invalid-argument", "timeZone must be a valid bounded time-zone identifier.");
  }
  const locale = optionalCanonicalizeLocale(request.data?.locale);
  const enabled = request.data?.enabled;
  const updateChoice = request.data?.updateChoice;
  if ((enabled !== undefined && typeof enabled !== "boolean") ||
      (updateChoice !== undefined && typeof updateChoice !== "boolean") ||
      (updateChoice === true && typeof enabled !== "boolean")) {
    throw new HttpsError("invalid-argument", "Invalid notification preference.");
  }

  try {
    const users = new FirestoreNotificationUserRepository(getFirestore());
    await users.setToken(uid, token, timeZone, locale, enabled, updateChoice === true);
    return { preferenceSupported: true };
  } catch (err) {
    logger.error("registerDeviceToken failed", { uid, error: (err as Error).message });
    throw new HttpsError("internal", "Could not register device token.");
  }
});

/**
 * Callable: removes the caller's *own* device registration (identified by
 * its own token), e.g. before sign-out so a signed-out device stops
 * receiving pushes meant for whoever signs in next on it - without
 * touching this user's other registered devices. App Check-enforced.
 */
export const unregisterDeviceToken = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign-in is required to unregister a device token.");
  }
  const expectedUid = request.data?.expectedUid;
  if (expectedUid !== undefined && expectedUid !== uid) {
    throw new HttpsError("permission-denied", "The signed-in account has changed.");
  }

  const token = parseDeviceToken(request.data?.token);
  if (!token) {
    throw new HttpsError("invalid-argument", "token must be a valid bounded FCM registration token.");
  }

  try {
    const users = new FirestoreNotificationUserRepository(getFirestore());
    await users.clearToken(uid, token);
  } catch (err) {
    logger.error("unregisterDeviceToken failed", { uid, error: (err as Error).message });
    throw new HttpsError("internal", "Could not unregister device token.");
  }
});

/**
 * Callable: updates the time zone of one already-registered device,
 * independent of its token, e.g. when the app detects the device's time
 * zone no longer matches what's on record. App Check-enforced.
 */
export const updateTimeZone = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign-in is required to update your time zone.");
  }

  const token = parseDeviceToken(request.data?.token);
  if (!token) {
    throw new HttpsError("invalid-argument", "token must be a valid bounded FCM registration token.");
  }
  const timeZone = parseTimeZone(request.data?.timeZone);
  if (!timeZone) {
    throw new HttpsError("invalid-argument", "timeZone must be a valid bounded time-zone identifier.");
  }

  try {
    const users = new FirestoreNotificationUserRepository(getFirestore());
    await users.setTimeZone(uid, token, timeZone);
  } catch (err) {
    logger.error("updateTimeZone failed", { uid, error: (err as Error).message });
    throw new HttpsError("internal", "Could not update time zone.");
  }
});

/**
 * Callable: toggles the daily push for one already-registered device,
 * without unregistering it - e.g. a Settings switch the user can flip
 * back on later without re-registering. App Check-enforced.
 */
export const setNotificationsEnabled = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign-in is required to update notification settings.");
  }

  const token = parseDeviceToken(request.data?.token);
  if (!token) {
    throw new HttpsError("invalid-argument", "token must be a valid bounded FCM registration token.");
  }
  const enabled = request.data?.enabled;
  if (typeof enabled !== "boolean") {
    throw new HttpsError("invalid-argument", "enabled must be a boolean.");
  }

  try {
    const users = new FirestoreNotificationUserRepository(getFirestore());
    await users.setNotificationsEnabled(uid, token, enabled);
  } catch (err) {
    logger.error("setNotificationsEnabled failed", { uid, error: (err as Error).message });
    throw new HttpsError("internal", "Could not update notification settings.");
  }
});

/**
 * Callable: records the caller's Terms of Service/Privacy Policy
 * acceptance. Rejects any version other than the server's current ones
 * (see policyVersions.ts) rather than trusting the client's claim.
 * App Check-enforced.
 */
/** Reserves the caller's unique handle. Does not mark the profile complete. */
export const reserveUsername = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign-in is required.");
  const username = parseUsername(request.data?.username);
  if (!username) throw new HttpsError("invalid-argument", "Username must be 3–24 letters, numbers, or underscores.");
  try {
    await new FirestoreUserProfileRepository(getFirestore()).reserveUsername(uid, username);
  } catch (err) {
    throw usernameHttpsError(err);
  }
});

/** Complete a verified account's profile without granting client Firestore write access. */
export const completeOnboardingProfile = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign-in is required.");
  if (request.auth?.token.email_verified !== true) {
    throw new HttpsError("permission-denied", "Verify your email first.");
  }
  const firstName = parseProfileName(request.data?.firstName);
  const lastName = parseProfileName(request.data?.lastName);
  const rawUsername = request.data?.username;
  const username = rawUsername === undefined ? undefined : parseUsername(rawUsername);
  if (firstName === null || lastName === null || username === null) {
    throw new HttpsError("invalid-argument", "Provide valid first and last names, plus a valid username when supplied.");
  }
  try {
    await new FirestoreUserProfileRepository(getFirestore()).completeProfile(uid, firstName, lastName, username);
  } catch (err) {
    throw usernameHttpsError(err);
  }
});

function usernameHttpsError(err: unknown): HttpsError {
  if (err instanceof UsernameTakenError) {
    return new HttpsError("already-exists", err.message);
  }
  if (err instanceof UsernameRequiredError) {
    return new HttpsError("invalid-argument", err.message);
  }
  logger.error("username profile write failed", { error: (err as Error).message });
  return new HttpsError("failed-precondition", "Unable to save that profile right now.");
}

export const acceptTerms = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign-in is required to accept the current policies.");
  }

  const termsVersion = request.data?.termsVersion;
  const privacyVersion = request.data?.privacyVersion;
  if (typeof termsVersion !== "number" || typeof privacyVersion !== "number") {
    throw new HttpsError("invalid-argument", "termsVersion and privacyVersion are required.");
  }

  try {
    const repo = new FirestoreUserProfileRepository(getFirestore());
    await acceptTermsCore(uid, termsVersion, privacyVersion, repo);
  } catch (err) {
    if (err instanceof StalePolicyVersionError) {
      throw new HttpsError("failed-precondition", err.message);
    }
    logger.error("acceptTerms failed", { uid, error: (err as Error).message });
    throw new HttpsError("internal", "Could not record policy acceptance.");
  }
});

/**
 * Hourly job: on each run, sendDailyNotifications filters every registered
 * device down to only those whose *local* time (from their own stored
 * time zone) currently reads 9am, and sends just that slice its "your
 * content is ready" push. Running hourly - rather than once at a single
 * fixed UTC instant - is what makes "9am" actually mean 9am in each
 * device's own time zone instead of 9am in whichever zone the function
 * happens to run in. See sendDailyNotifications for the tracked limitation
 * of an hourly poll vs. exact per-device scheduling.
 *
 * Respects both systemConfig/global kill switches: dailyContentEnabled
 * (this job also selects content, same as getTodayContent) and
 * notificationsEnabled (an emergency stop for the push itself, e.g. an
 * FCM incident, independent of content selection).
 */
export const sendDailyNotificationsJob = onSchedule("every 1 hours", async () => {
  const systemConfig = new FirestoreSystemConfigRepository(getFirestore());
  const config = await systemConfig.getConfig();
  if (!config.dailyContentEnabled || !config.notificationsEnabled) {
    logger.info("sendDailyNotifications skipped: disabled by systemConfig/global", config);
    return;
  }

  const repo = new FirestoreContentRepository(getFirestore());
  const users = new FirestoreNotificationUserRepository(getFirestore());
  const fcm = new FirebaseFcmSender(getMessaging());
  const profiles = new FirestoreUserProfileRepository(getFirestore());
  const summary = await sendDailyNotifications(users, repo, fcm, profiles);
  logger.info("sendDailyNotifications complete", summary);
});

/**
 * Hourly: one "your free trial ends soon" push per free trial, sent within
 * a day of the trial's end to devices with notifications on, after
 * re-checking with Google Play that the trial is still active and
 * auto-renewing (see trialEndingReminders.ts). Honors the
 * systemConfig/global notificationsEnabled kill switch. Post-launch (v1.1).
 */
export const sendTrialEndingRemindersJob = onSchedule("every 1 hours", async () => {
  const systemConfig = new FirestoreSystemConfigRepository(getFirestore());
  const config = await systemConfig.getConfig();
  if (!config.notificationsEnabled) {
    logger.info("sendTrialEndingReminders skipped: disabled by systemConfig/global", config);
    return;
  }
  const summary = await sendTrialEndingReminders(
    new FirestoreTrialReminderRepository(getFirestore()),
    createBillingRepository(),
    new FirestoreNotificationUserRepository(getFirestore()),
    new FirebaseFcmSender(getMessaging()),
  );
  logger.info("sendTrialEndingReminders complete", summary);
});

/**
 * Daily continuous content agent: writes at most DAILY_DRAFT_LIMIT (2)
 * duplicate-screened, review-required practical drafts per UTC day from the
 * next verified source passage in rotation (see contentAgent.ts). The cap is
 * a transactional counter, so retries and overlapping invocations cannot
 * exceed it. It never publishes; drafts go through approve-draft review like
 * any other draft.
 *
 * Off unless systemConfig/global.contentGenerationEnabled is exactly true.
 * Each run transactionally claims its rotation slot (keyed by the schedule
 * tick, with a lease against overlapping runs) and writes a
 * contentGenerationRuns report. No retries: a failed run is recorded and the
 * next day's run moves on to the next passage.
 */
export const generateContentDraftsJob = onSchedule(
  { schedule: "every day 04:00", timeZone: "UTC", secrets: [ANTHROPIC_API_KEY_SECRET], timeoutSeconds: 1800, retryCount: 0 },
  async (event) => {
    const db = getFirestore();
    const config = await new FirestoreSystemConfigRepository(db).getConfig();
    if (!config.contentGenerationEnabled) {
      logger.info("generateContentDrafts skipped: contentGenerationEnabled is not true in systemConfig/global");
      return;
    }
    // One run identity per scheduled tick, so a duplicate delivery of the same tick is skipped.
    const runId = `run-${(event.scheduleTime || new Date().toISOString()).replace(/[^0-9A-Za-z]/g, "")}`;
    const report = await runContentAgentCycle({
      runId,
      settings: { enabled: true, batchSize: config.contentGenerationBatchSize },
      passages: loadSourcePassages(),
      sources: loadContentSources(),
      generator: new ClaudeDraftGenerator(),
      repo: new FirestoreContentAdminRepository(db),
      state: new FirestoreContentAgentStateRepository(db),
      now: new Date(),
      clock: () => new Date(),
    });
    const summary = { ...report, accepted: report.accepted.length, rejected: report.rejected.length };
    if (report.status === "failed") logger.error("generateContentDrafts failed", summary);
    else logger.info("generateContentDrafts complete", summary);
  },
);

/**
 * 1st-gen Auth trigger: creates users/{uid} the moment a new Firebase Auth
 * account exists, so the client never creates its own profile document.
 * 1st-gen triggers coexist fine with the 2nd-gen callables/scheduled
 * functions used everywhere else in this codebase.
 */
export const onUserCreated = authV1.user().onCreate(async (user) => {
  const repo = new FirestoreUserProfileRepository(getFirestore());
  await createUserProfileOnSignUp(user.uid, repo);
});

/**
 * Callable: permanently deletes the caller's profile, delivery history,
 * live Play subscription (canceled, not just its local record erased),
 * and Firebase Auth account. Self-delete only — like every other callable
 * here, uid comes exclusively from the verified auth context, so a client
 * can never delete another user's account. App Check-enforced.
 */
export const deleteUserData = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign-in is required to delete your account.");
  }

  try {
    const billing = createBillingRepository();
    const repo = new FirestoreAccountDeletionRepository(getFirestore(), getAuth(), billing);
    await deleteAccount(uid, repo);
  } catch (err) {
    logger.error("deleteUserData failed", { uid, error: (err as Error).message });
    throw new HttpsError("internal", "Could not delete account data.");
  }
});

function requireVerifiedCommunityUid(request: { auth?: { uid?: string; token?: { email_verified?: boolean } } }): string {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign-in is required to access the Coven circle.");
  }
  if (request.auth?.token?.email_verified !== true) {
    throw new HttpsError("permission-denied", "Verify your email before accessing the Coven circle.");
  }
  return uid;
}

function mapCommunityError(err: unknown, context: string, uid: string): HttpsError {
  if (err instanceof HttpsError) return err;
  const name = (err as Error)?.name ?? "";
  const message = (err as Error)?.message ?? "Community request failed.";
  switch (name) {
  case "SubscriptionRequiredError":
    return new HttpsError("permission-denied", "An active membership is required for the Coven circle.", {
      reason: "SUBSCRIPTION_REQUIRED",
    });
  case "PolicyAcceptanceRequiredError":
    return new HttpsError("failed-precondition", message, { reason: "POLICY_ACCEPTANCE_REQUIRED" });
  case "InactiveCommunityFocusError":
    return new HttpsError("failed-precondition", message, { reason: "INACTIVE_COMMUNITY_FOCUS" });
  case "InvalidFocusIdError":
  case "InvalidPresenceCoordinateError":
  case "EmptyPostMessageError":
  case "PostMessageTooLongError":
  case "DisallowedPostContentError":
  case "InvalidReportReasonError":
  case "SelfActionNotAllowedError":
    return new HttpsError("invalid-argument", message);
  case "RateLimitExceededError":
    return new HttpsError("resource-exhausted", message);
  case "DuplicateReportError":
    return new HttpsError("already-exists", message);
  case "ForumPostNotFoundError":
    return new HttpsError("not-found", message);
  case "ForbiddenPostActionError":
    return new HttpsError("permission-denied", message);
  default:
    logger.error(`${context} failed`, { uid, error: message });
    return new HttpsError("internal", "Unable to complete Coven request right now.");
  }
}

/**
 * Callable: Loads the active operator-configured community focus, join state,
 * and recent sanitized activity feed.
 */
export const getActiveCommunityFocusCallable = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireVerifiedCommunityUid(request);
  const { getActiveCommunityFocus } = await import("./community/communityFocus");
  const focusId = typeof request.data?.focusId === "string" ? request.data.focusId : "default_global_focus";

  try {
    return await getActiveCommunityFocus(uid, focusId, getFirestore());
  } catch (err) {
    throw mapCommunityError(err, "getActiveCommunityFocus", uid);
  }
});

/**
 * Callable: Idempotently joins an active community focus and sets an intention spark.
 * Premium subscription and current policies required.
 */
export const joinCommunityFocusCallable = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireVerifiedCommunityUid(request);
  const { joinCommunityFocus } = await import("./community/communityFocus");
  const focusId = typeof request.data?.focusId === "string" ? request.data.focusId : "default_global_focus";
  const coarseRegion = typeof request.data?.coarseRegion === "string" ? request.data.coarseRegion : undefined;
  const category = typeof request.data?.category === "string" ? request.data.category : undefined;

  try {
    return await joinCommunityFocus(uid, { focusId, coarseRegion, category }, getFirestore());
  } catch (err) {
    throw mapCommunityError(err, "joinCommunityFocus", uid);
  }
});

/**
 * Callable: Ephemeral presence heartbeat for the live coven altar.
 * Returns aggregate anonymized spark positions for globe visualization without PII.
 */
export const heartbeatCommunityPresenceCallable = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireVerifiedCommunityUid(request);
  const { heartbeatCommunityPresence } = await import("./community/communityPresence");
  const focusId = typeof request.data?.focusId === "string" ? request.data.focusId : "default_global_focus";
  const latFraction = typeof request.data?.latFraction === "number" ? request.data.latFraction : undefined;
  const lngFraction = typeof request.data?.lngFraction === "number" ? request.data.lngFraction : undefined;

  try {
    return await heartbeatCommunityPresence(uid, { focusId, latFraction, lngFraction }, getFirestore());
  } catch (err) {
    throw mapCommunityError(err, "heartbeatCommunityPresence", uid);
  }
});

/**
 * Callable: Promptly removes the caller's ephemeral presence lease on screen exit.
 */
export const leaveCommunityPresenceCallable = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireVerifiedCommunityUid(request);
  const { leaveCommunityPresence } = await import("./community/communityPresence");

  try {
    return await leaveCommunityPresence(uid, getFirestore());
  } catch (err) {
    throw mapCommunityError(err, "leaveCommunityPresence", uid);
  }
});

/**
 * Callable: Creates a community forum post using the author's concealed username.
 */
export const createForumPostCallable = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireVerifiedCommunityUid(request);
  const { createForumPost } = await import("./community/communityForum");
  const message = typeof request.data?.message === "string" ? request.data.message : "";

  try {
    return await createForumPost(uid, { message }, getFirestore());
  } catch (err) {
    throw mapCommunityError(err, "createForumPost", uid);
  }
});

/**
 * Callable: Lists recent active forum posts with cursor pagination, excluding blocked authors.
 */
export const listActiveForumPostsCallable = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireVerifiedCommunityUid(request);
  const { listActiveForumPosts } = await import("./community/communityForum");
  const limitCount = typeof request.data?.limit === "number" ? request.data.limit : 20;
  const beforeMillis = typeof request.data?.beforeMillis === "number" ? request.data.beforeMillis : undefined;

  try {
    return await listActiveForumPosts(uid, getFirestore(), { limitCount, beforeMillis });
  } catch (err) {
    throw mapCommunityError(err, "listActiveForumPosts", uid);
  }
});

/**
 * Callable: Soft-deletes the caller's own forum post while preserving moderation records.
 */
export const deleteOwnForumPostCallable = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireVerifiedCommunityUid(request);
  const { deleteOwnForumPost } = await import("./community/communityForum");
  const postId = typeof request.data?.postId === "string" ? request.data.postId : "";

  try {
    return await deleteOwnForumPost(uid, postId, getFirestore());
  } catch (err) {
    throw mapCommunityError(err, "deleteOwnForumPost", uid);
  }
});

/**
 * Callable: Submits a deduplicated UGC content report and auto-quarantines at threshold.
 */
export const reportCommunityContentCallable = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireVerifiedCommunityUid(request);
  const { reportCommunityContent } = await import("./community/communityForum");
  const targetId = typeof request.data?.targetId === "string" ? request.data.targetId : "";
  const reason = typeof request.data?.reason === "string" ? request.data.reason : "";
  const note = typeof request.data?.note === "string" ? request.data.note : undefined;

  try {
    return await reportCommunityContent(
      uid,
      { targetType: "forum_post", targetId, reason, note },
      getFirestore(),
    );
  } catch (err) {
    throw mapCommunityError(err, "reportCommunityContent", uid);
  }
});

/**
 * Callable: Blocks the author of a forum post without exposing their UID to clients.
 */
export const blockCommunityUserCallable = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireVerifiedCommunityUid(request);
  const { blockCommunityUserByPost } = await import("./community/communityForum");
  const postId = typeof request.data?.postId === "string" ? request.data.postId : "";

  try {
    return await blockCommunityUserByPost(uid, postId, getFirestore());
  } catch (err) {
    throw mapCommunityError(err, "blockCommunityUser", uid);
  }
});

/**
 * Callable: Unblocks a previously blocked Coven member by concealed username.
 */
export const unblockCommunityUserCallable = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireVerifiedCommunityUid(request);
  const { unblockCommunityUserByUsername } = await import("./community/communityForum");
  const username = typeof request.data?.username === "string" ? request.data.username : "";

  try {
    return await unblockCommunityUserByUsername(uid, username, getFirestore());
  } catch (err) {
    throw mapCommunityError(err, "unblockCommunityUser", uid);
  }
});



