# Google Play release compliance — Wiccan

Last audited: **2026-10-12**; status and domain references refreshed **2026-11-19** (see [STATUS.md](STATUS.md)). Audited against the repository and Google Play's official
developer-policy/help pages. Recheck the linked policies immediately before
submission because Play requirements and Console questions change.

This is an engineering and release audit, not legal advice. The repository now
contains Wiccan-specific native Terms, Privacy, and Content & Safety screens,
but a qualified attorney/privacy reviewer and the legal app owner must approve
the final public documents.

## Release decision

**Not ready for public Play submission yet.** The code-level placement and
disclosures are implemented, but the following owner/Console work cannot be
truthfully completed from the repository:

- finish the `wiccan.app` DNS records in Cloudflare, deploy `hosting/` to
  Firebase Hosting and confirm `https://wiccan.app/terms.html`, `/privacy.html`
  and `/delete-account.html` load; monitor `hello@wiccan.app`, which the app,
  policies and deletion page name as the support and privacy contact;
- select the **18+** target audience in Play Console (Terms v4 requires users
  to be 18 or older, and the policy gate asks them to confirm it);
- complete Data Safety, content-rating, app-access, ads, and health declarations;
- provide a reusable reviewer account plus free review access to premium content;
- build a signed bundle (the release workflow needs its four `RELEASE_*`
  secrets) and upload it; configure the subscription products, Play Developer
  API, RTDN, app signing, store listing, screenshots, and production Firebase/App Check settings;
- have a qualified reviewer approve the Terms, Privacy, rights, retention, and
  regional consumer/subscription language.

Do not mark these complete until the Play Console and public URLs can be opened
and verified from a signed-out browser/device.

### Play Console state (2026-11-19)

The Play Console app is a **draft**: no bundle uploaded, no store listing, and
all 11 App content declarations pending. The developer account is a **personal
account**, so production access requires a closed test with **at least 12
testers opted in for 14 days**; there are **0 testers so far**. Plan the first
upload as Internal testing, then Closed testing.

## Curated Play Console answers

These answers reflect the current code. Re-audit if functionality or SDKs change.

| Console topic | Wiccan answer | Evidence / release note |
|---|---|---|
| Contains ads | **Yes, if AdMob ships enabled** (`play-services-ads` + UMP + `AD_ID` are merged with Google test IDs until real AdMob IDs ship) | Google Mobile Ads SDK + UMP; one Grimoire banner for non-subscribers only. Data safety, advertising ID and app-ads.txt steps: `docs/ADMOB.md`. |
| In-app purchases | **Yes — subscriptions** | Google Play Billing; monthly/yearly UI and product IDs (`wiccan_premium_monthly`, `wiccan_premium_yearly`) + `winback`-tagged offers verified by backend. |
| App access restricted | **Yes** | Sign-in, policy acceptance and an active subscription or trial gate the app. Supply reviewer instructions and credentials. |
| User-generated content | **Yes — Coven Circle Forum (subscriber-only)** | Verified, subscribed 18+ members with accepted policies can post short reflections (max 500 chars, external URLs blocked, 15s cooldown) under a server-derived concealed `@username`. Includes in-app Report (5 reasons, deduplicated, auto-quarantine at 3 unique reports + `moderationActions` log), Block author (immediate client hide + server-side filtering), and soft-delete own post (`communityForum.ts`). |
| Social/chat features | **Yes — moderated Coven Circle Forum & ephemeral presence** | Shared global focus count (`joinCommunityFocusCallable`), 3-minute TTL ephemeral presence dots (`heartbeatCommunityPresenceCallable`), and public-to-subscribers Circle Forum (`listActiveForumPostsCallable`). No direct private DMs. |
| User-facing generative AI | **No** | The app cannot generate content. An operator tool drafts lessons from historical source passages; they are published after an automated and AI review under the owner's authorization. This is an inference from the current Play definition; recheck if generation is ever exposed in-app. |
| News app | **No** | Historical/spiritual daily content, not news. |
| Government app | **No** | No government affiliation or service. |
| Health app declaration | **Recommended: No health features** | Wiccan is educational/spiritual reflection and disclaims diagnosis/treatment. Confirm that the store listing and every published lesson avoid health/medical claims; otherwise reassess. |
| Target audience | **Recommended: adults 18+ only** | Conservative fit for occult themes, potions/materials, and safety responsibility. The owner must confirm this selection; do not market to children. |
| Store category | **Education — owner approved** | The listing leads with historical sources, citations and guided study without claiming accreditation or guaranteed outcomes. Keep the target audience adults 18+ only; do not opt into Families or Teacher Approved. |
| Approximate location | **Yes — optional, limited sharing** | The app requests `ACCESS_COARSE_LOCATION` only after the user taps the Home location option and chooses Continue on the in-app explanation, then allows the system prompt. The fix stays on-device to time planetary hours and pick the nearest U.S. NOAA tide station; coordinates are not sent to Wiccan's servers or stored in the account and are not passed to AdMob. Tide loads send only a public NOAA station ID and date to NOAA CO-OPS over HTTPS. The app works fully if the user declines. Analytics-derived approximate location is collected only after analytics opt-in. With AdMob (free users), Google derives a general location from the IP address — see the Data safety rows below and `docs/ADMOB.md`. Precise location is not collected or requested. An IANA time-zone string is stored for notification timing and is not used to derive location. |
| Account creation | **Yes** | Email/password or Google sign-in. |
| Account deletion | **Yes** | In-app Settings → Delete Account, and the public page at https://wiccan.app/delete-account, which is live. |

### Google sign-in production state

The production Firebase project has Google and Email/Password providers enabled,
and `app/src/prod/google-services.json` contains the nonblank web OAuth client
that generates `default_web_client_id`. Repository checks fail if that client is
removed or blank. Do not treat this configuration as end-to-end sign-in proof:
the release owner must still match the installed build and Play App Signing
certificate fingerprints to Firebase, then verify Google sign-in on a physical
device using the Play-distributed build.

### Content rating answers

Answer the live IARC wording honestly. Wiccan should disclose supernatural,
occult, witchcraft, spell, potion, and ritual themes even though the content is
educational/spiritual, as well as the moderated, subscriber-only Coven Circle
Forum (user-generated text posts with report, block, and auto-quarantine
controls). Also disclose any references to fire, plants, substances, or
historical violence if the live published pool contains them. Current code has
no gambling, sexual content, or unmoderated private chat. The rating authority,
not this repository, assigns the final rating.

### App-access review instructions

In Play Console, select that some/all functionality is restricted and provide:

1. a reusable email/password reviewer account that does not require personal
   information, one-time codes, location, or an expiring link;
2. steps: sign in → review/accept native policies → Today → Grimoire → Settings → Spell Crafting / Cabinet / Coven;
3. a way to review Premium without payment, such as a pre-entitled reviewer
   account or Google-approved license-testing configuration;
4. a note that the policies are reachable before sign-in, at the blocking
   acceptance gate, in Settings, and from the subscription screen;
5. English instructions and any special Firebase/App Check test-track steps.

Never place production administrator credentials in the review instructions.

## Data Safety declaration

Google requires the declaration to include data handled by third-party SDKs,
including pseudonymous data. Transfers to a qualifying service provider may not
count as “sharing” under Play's definition, but the data is still “collected.”
The owner must verify contracts and the exact current form before submitting.

Recommended rows for the current build:

| Play data type | Collected | Shared | Required / optional | Purposes |
|---|---:|---:|---|---|
| Email address | Yes | No* | Required for email auth; Google account choice is optional | Account management, app functionality, security |
| User IDs | Yes | No* | Required (includes concealed `@username` handle) | Account management, app functionality, fraud prevention/security |
| Other user-generated content (Coven Forum posts & reports) | Yes | Partial (visible to other subscribed Coven members by concealed `@username`) | **Optional** — only collected if the subscriber submits a Coven Circle Forum post, report, or block | App functionality, fraud prevention/security |
| Purchase history | Yes | No* | Optional (only subscribers/restores) | App functionality, Analytics, account management, fraud prevention/security |
| App interactions | Yes | No* | **Optional** — Firebase Analytics runs only after opt-in (onboarding or Settings) | Analytics |
| Crash logs | Yes | No* | **Optional** — Crashlytics runs only after opt-in | Analytics, app functionality |
| Diagnostics | Yes | No* | **Optional** — Crashlytics diagnostics only after opt-in | Analytics, app functionality |
| Device or other IDs | Yes | No* | FCM/App Check identifiers are handled by current SDKs | App functionality, security, developer communications |
| Approximate location | Yes | Partial (NOAA CO-OPS only) | **Optional** — coarse device location stays on-device for planetary hours and nearest NOAA station selection; coordinates are not sent to Wiccan servers or AdMob. Tide requests send only a derived public NOAA station identifier and date to NOAA over HTTPS. Analytics-derived approximate location is collected only after analytics opt-in. The app works fully if the user declines location. Coven presence globe uses session-randomized display offsets, not device GPS. | App functionality, Analytics |
| Approximate location (AdMob, IP-derived; only once ads ship) | Yes | Yes (Google AdMob) | Required for ad delivery to free users | Advertising or marketing, Fraud prevention |
| Precise location | No | No | Not collected | — |
| Contacts, messages, photos/videos, audio/microphone, files | No | No | Not collected (`RECORD_AUDIO` is not requested; Ritual Flow Mode uses timer + visual cadence only; Spell Crafting & Cabinet persist strictly on-device in Room) | — |
| Health/fitness data | No | No | Not collected | — |
| Payment card/bank details | No | No | Handled by Google Play, not Wiccan | — |

`*` “No sharing” assumes Google/Firebase processing qualifies for Play's service-
provider exception and no undisclosed export is configured. Verify this rather
than copying the answer blindly.

Additional form answers:

- **Encrypted in transit:** Yes, for the app/Firebase/Play paths in this repo.
- **Users can request deletion:** Yes — in app (Settings → Delete Account) and at
  the live public page `https://wiccan.app/delete-account`. Deletion also removes
  `communityPresence`, `forumRateLimits`, private `blockedUsers`, per-account
  Room `personal_spells`/`cabinet_inventory`, and scrubs authored `forumPosts`.
- **Independent security review:** Do not claim one unless a qualifying review
  has actually been completed and remains valid.
- **Data sale:** No.
- **Behavioral advertising:** No for builds without AdMob. With AdMob, personalized ads are possible where the user consents (UMP), so update this answer and the Data safety form per `docs/ADMOB.md`.

Explicit Analytics events are `sign_up_completed`, `daily_content_viewed`,
`paywall_viewed`, `subscription_started`, `subscription_lapsed`, and
`account_deleted`; Firebase SDK automatic events/identifiers must also be
included in the final declaration.

## Privacy and account deletion

Google Play requires a public, non-geofenced, non-PDF privacy-policy URL in the
store listing and in the app. It must identify the developer/contact, describe
collection/use/sharing, security, retention, and deletion. The account-deletion
requirement needs both:

- **in app:** Settings → Delete Account; and
- **outside app:** a working public page where a user can request deletion
  without reinstalling Wiccan.

The current deletion implementation first cancels every known active Google Play
auto-renewal. If Play cancellation fails, deletion stops so the user can retry;
it does not silently remove the local account while billing continues. Once
confirmed, it deletes delivery history, usage reservations, devices, subscription
records, community presence/blocks/rate-limits, scrubs authored forum posts,
clears local Room tables (`personal_spells`, `cabinet_inventory`,
`cached_daily_content`), and deletes the profile and Firebase Auth account.
Limited pseudonymous purchase-token and account hashes may remain for
anti-fraud/anti-replay purposes; the Privacy Policy and deletion page state that
purpose and that they are kept only as long as needed to stop a purchase being
reused on another account.

The public pages live in `hosting/` and are served by Firebase Hosting
(project `wiccan-android`) at `https://wiccan.app`: `/terms.html`, `/privacy.html`,
`/content-safety.html`, `/potion-safety.html`, `/delete-account.html`. Terms, Privacy and
Content & Safety are word-for-word copies of `WiccanLegalDocuments`;
`LegalDocumentsTest` fails if they drift, so change both together and bump
`PolicyVersions` (app and `functions/src/policyVersions.ts`) for material
Terms/Privacy changes. The operator is Jaime Sorrow (individual developer, Alaska); Terms are governed by Alaska law.

## Terms, user responsibilities, and screen placement

Current native policy versions (Terms `7` / Privacy `8`) include Wiccan-specific terms and disclosures:

- historical, educational, and spiritual-reflection purpose;
- an explicit “No promise or guarantee of results” section: no spell, potion,
  ritual, ceremony, or other practice is promised to produce any effect, and
  descriptions of a practice's purpose report historical claims, not facts;
- no medical, mental-health, legal, financial, or emergency advice;
- no ingestion, inhalation, topical use, burning, or mixing of unknown or
  hazardous materials; fire, ventilation, allergy, poison-control, wildlife,
  property, consent, and local-law responsibilities;
- AI-assisted drafts are drawn from historical grimoires and ancient magical texts
  and are published after an automated and AI review under the owner's authorization,
  checking source citation, that each lesson is a full step-by-step practice, and
  safety, rights, and originality;
- recurring Play billing, localized price/period, cancellation, continued access
  through the paid period, refunds, restoration, and account-deletion effects;
- privacy categories, processors, no sale/no ads, security, retention, deletion,
  and pseudonymous anti-fraud retention.

Placement is intentionally layered:

| Location | Purpose |
|---|---|
| Sign-in / create account | Terms and Privacy are viewable before account creation; copy explains that acceptance follows. |
| Post-auth policy gate | Blocks the app until four separate statements are checked (18+, Terms, Privacy, no promised results + Content & Safety); the server also refuses content until the current versions are recorded. |
| Paywall | Terms and Privacy sit beside the localized recurring price and renewal/cancellation disclosure. |
| Settings | Permanent access to Terms, Privacy, Content & Safety, support, subscription management, and account deletion. |

Android and Functions policy constants are synchronized (`TERMS = 7`, `PRIVACY = 8` in
`PolicyVersions`, `functions/src/policyVersions.ts`, and `firestore.rules`); any
future material change (such as adding Coven UGC disclosure prose) must bump
these versions and `hosting/` pages together in a coordinated PR.

## Subscription compliance

The paywall must keep all of these visible before purchase:

- localized Google Play price and the selected monthly or yearly billing period;
- automatically renews until canceled;
- Play charges the payment method on confirmation;
- cancellation through Google Play and normal access through the paid period;
- Terms and Privacy links;
- clear premium benefits and a working Restore Purchases action;
- the required subscription (a free trial for eligible new subscribers:
  7 days monthly, 14 days yearly, shown at checkout) is disclosed before
  purchase; there is no free content plan.

The current UI supports `wiccan_premium_monthly` and
`wiccan_premium_yearly`, but must show a plan only when Google Play returns a
real offer with its localized price and billing period. Repository planning
prices are not authoritative; Play Console localized prices are authoritative.

## Permissions and SDK audit

The main manifest requests only:

- `INTERNET` — Firebase, authentication, content, billing verification;
- `POST_NOTIFICATIONS` — runtime permission for optional daily notifications;
- `ACCESS_COARSE_LOCATION` — optional runtime permission, requested only from the
  Home location option, for on-device planetary-hour timing (added in #207). The
  fix never leaves the device and is not passed to AdMob; the app works without it.
- `AD_ID` (plus `ACCESS_NETWORK_STATE` and `ACCESS_ADSERVICES_*` merged by `play-services-ads`) — currently uses Google test AdMob IDs; see `docs/ADMOB.md`.

No precise location, contacts, camera, microphone (`RECORD_AUDIO`), storage/media,
health, SMS, phone, or accessibility permission is requested. Re-run this audit
whenever a dependency, manifest, SDK, or data flow changes.

SDKs that affect the Data Safety form: Firebase Auth, Firestore, Functions,
Messaging, Analytics, Crashlytics, App Check/Play Integrity, Google Credential
Manager/Google ID, Google Play Billing, and Google Mobile Ads / UMP.

## Store listing and technical release checklist

- [ ] 512×512 PNG app icon and 1024×500 feature graphic (prepared in
  `brand/exports/google-play/`; not yet uploaded).
- [ ] Upload 6–8 current screenshots from a Play-distributed production build:
  Today steps, historical brief + citation, Grimoire, paywall with real
  localized Play prices, themes, Spell Crafting / Cabinet / Coven (if included in
  the uploaded build), and the verified widget. Marketing-site screenshots are
  not production evidence.
- [ ] Add a 30-second caption-only promo video of the same real flow; no outcome
  claims or unverified feature footage.
- [ ] Keep decorative/editorial photography separate from the required real-app
  screenshot set; it neither replaces nor counts as a production screenshot.
- [ ] Set category to Education, keep target audience at adults 18+ only, and do
  not join Families or Teacher Approved.
- [ ] Use the history-first short/full descriptions in `PLAY_STORE_LISTING.md`
  and compare every claim with the uploaded build and published content.
- [ ] Set **Contains ads** accurately in Play Console (`Yes` while `play-services-ads`
  & `AD_ID` remain merged in the manifest, or strip/gate per `docs/ADMOB.md`)
  and confirm **In-app purchases** + **User-generated content (Coven Forum)**
  declarations are completed.
- [ ] Configure Play Console billing & win-back settings (Issue #196): grace period
  **7 days** monthly / **14 days** yearly, account hold **on** (30 days), pause
  **off**, RTDN topic `projects/wiccan-android/topics/play-rtdn`, and lapsed
  offers tagged `winback`.
- [ ] Production signing/App Signing configured. The four `RELEASE_*`
  repository secrets produced a verified signed bundle in
  [Release bundle run 44897968528](https://github.com/jaimesorrow/Wiccan/actions/runs/44897968528);
  confirm Play App Signing at the first upload. Increment the version code for every later
  upload (`versionCode` is currently 4).
- [ ] Current target API policy rechecked. Repo currently uses `targetSdk = 36`.
- [ ] Production Firebase, App Check/Play Integrity, Auth certificates, Functions,
  Firestore rules/indexes/TTL (`communityPresence`, `forumPosts`, `communityActivity`),
  `communityFocus/default_global_focus` seed, SMTP (`#86`), content, billing, RTDN, and alerts verified.
- [ ] Closed/internal-track real-device pass: Google/email auth, policy gate,
  Today, Grimoire, Spell Crafting, Cabinet, Coven (two accounts for focus/presence/forum
  report & block), notifications, monthly/yearly purchase, restore, cancel, lapse,
  account deletion, and external deletion request.
- [ ] Store listing claims compared against every published content item.
- [ ] Rights/source review complete for published ancient-grimoire content.

## Official Google sources

- [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311)
- [Account deletion requirements](https://support.google.com/googleplay/android-developer/answer/13327111)
- [Data Safety form guidance](https://support.google.com/googleplay/android-developer/answer/10787469)
- [Subscriptions policy](https://support.google.com/googleplay/android-developer/answer/9900533)
- [Prepare an app for review / App content](https://support.google.com/googleplay/android-developer/answer/9859455)
- [Target API requirements](https://support.google.com/googleplay/android-developer/answer/11926878)
- [AI-generated content policy](https://support.google.com/googleplay/android-developer/answer/13985936)
- [Health apps declaration](https://support.google.com/googleplay/android-developer/answer/14738291)
- [Google Play Developer Program Policies](https://play.google.com/about/developer-content-policy/)

Also follow [PRODUCTION_SETUP.md](PRODUCTION_SETUP.md),
[RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md), and
[FIREBASE_SETUP.md](FIREBASE_SETUP.md).
