#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

failures=0

pass() { printf 'PASS  %s\n' "$1"; }
fail() { printf 'FAIL  %s\n' "$1"; failures=$((failures + 1)); }
warn() { printf 'WARN  %s\n' "$1"; }

require_grep() {
  local pattern="$1" file="$2" label="$3"
  if grep -Eq "$pattern" "$file"; then pass "$label"; else fail "$label"; fi
}

forbid_grep() {
  local pattern="$1" file="$2" label="$3"
  if grep -Eq "$pattern" "$file"; then fail "$label"; else pass "$label"; fi
}

echo "Wiccan release identity / security preflight"
echo "==========================================="

require_grep 'applicationId = "com\.jaimesorrow\.wiccan"' app/build.gradle.kts   'installed applicationId matches Firebase / Play identity'
require_grep 'namespace = "com\.wiccan\.app"' app/build.gradle.kts   'Android namespace matches the product namespace'
require_grep 'compileSdk = 37' app/build.gradle.kts 'compileSdk is API 37'
# targetSdk trails compileSdk deliberately. Raising compileSdk only lets
# newer APIs be referenced; raising targetSdk opts the app into new runtime
# behavior, which cannot be validated without a device. Keep them separate.
require_grep 'targetSdk = 36' app/build.gradle.kts 'targetSdk is API 36'
require_grep 'minSdk = 24' app/build.gradle.kts 'minSdk is API 24'

require_grep '"production": "wiccan-android"' .firebaserc   'Firebase production alias is wiccan-android'
forbid_grep 'REPLACE_WITH_PRODUCTION_FIREBASE_PROJECT_ID' .firebaserc   'production Firebase alias is not a placeholder'

require_grep '^ANDROID_PACKAGE_NAME=$' functions/.env.example   'Functions environment requires a project-specific package ID'
require_grep 'const packageName = process\.env\.ANDROID_PACKAGE_NAME;' functions/src/index.ts   'Play Developer API reads the project-specific package ID'
forbid_grep 'process\.env\.ANDROID_PACKAGE_NAME \?\? ' functions/src/index.ts   'Play Developer API has no production package fallback'

require_grep 'debugImplementation\(libs\.firebase\.appcheck\.debug\)' app/build.gradle.kts   'App Check debug provider is debug-only'
forbid_grep '^\s*implementation\(libs\.firebase\.appcheck\.debug\)' app/build.gradle.kts   'release classpath excludes App Check debug provider'
require_grep 'PlayIntegrityAppCheckProviderFactory'   app/src/release/kotlin/com/jaimesorrow/wiccan/appcheck/ReleaseAppCheckModule.kt   'release builds use Play Integrity App Check'

require_grep 'const CALLABLE_OPTIONS = \{ enforceAppCheck: process\.env\.FUNCTIONS_EMULATOR !== "true" \};' functions/src/index.ts   'App Check is disabled only by the Functions emulator runtime'
for fn in getTodayContent verifyPurchase registerDeviceToken unregisterDeviceToken updateTimeZone setNotificationsEnabled acceptTerms deleteUserData getActiveCommunityFocusCallable joinCommunityFocusCallable heartbeatCommunityPresenceCallable leaveCommunityPresenceCallable createForumPostCallable listActiveForumPostsCallable deleteOwnForumPostCallable reportCommunityContentCallable blockCommunityUserCallable unblockCommunityUserCallable; do
  if grep -Eq "export const ${fn} = onCall\\(CALLABLE_OPTIONS" functions/src/index.ts; then
    pass "${fn} uses production-enforced App Check options"
  else
    fail "${fn} uses production-enforced App Check options"
  fi
done
require_grep '\{ \.\.\.CALLABLE_OPTIONS, secrets: \[SMTP_URL\] \}' functions/src/index.ts \
  'sendVerificationEmail keeps App Check enforcement while binding SMTP_URL'

require_grep 'buildConfigField\("boolean", "USE_FIREBASE_EMULATORS", "false"\)' app/build.gradle.kts   'release builds cannot enable Firebase emulators'

if grep -A4 -F 'match /users/{uid} {' firestore.rules | grep -Fq 'allow write: if false;'; then
  pass 'users collection client writes are denied'
else
  fail 'users collection client writes are denied'
fi

if grep -A3 -F 'match /users/{uid}/devices/{deviceId} {' firestore.rules | grep -Fq 'allow read, write: if false;'; then
  pass 'device registration client access is denied'
else
  fail 'device registration client access is denied'
fi

require_grep 'runTransaction' functions/src/firestoreContentRepository.ts   'daily selection uses a Firestore transaction'
require_grep '\$\{uid\}_\$\{today\}' functions/src/firestoreContentRepository.ts   'daily history has deterministic uid/date identity'

forbid_grep 'export const (generateDraft|approveDraft)\s*=\s*on(Call|Request)' functions/src/index.ts   'admin content generation is not publicly callable'

require_grep 'onMessagePublished\(\{ topic: PLAY_RTDN_TOPIC, retry: true \}' functions/src/index.ts   'Play RTDN retries transient failures'
require_grep '^\s*throw err;' functions/src/index.ts   'Play RTDN rethrows failures for retry'

require_grep 'tools:node="remove"' app/src/main/AndroidManifest.xml   'default WorkManager initializer is removed'
require_grep 'WorkManager\.initialize\(this, workManagerConfiguration\)'   app/src/main/kotlin/com/jaimesorrow/wiccan/WiccanApplication.kt   'WorkManager uses the Hilt-aware configuration'

require_grep 'const val TERMS = 7' app/src/main/kotlin/com/jaimesorrow/wiccan/domain/model/PolicyVersions.kt   'Android uses current Terms version 7'
require_grep 'const val PRIVACY = 8' app/src/main/kotlin/com/jaimesorrow/wiccan/domain/model/PolicyVersions.kt   'Android uses current Privacy version 8'
require_grep 'CURRENT_TERMS_VERSION = 7' functions/src/policyVersions.ts   'Functions uses current Terms version 7'
require_grep 'CURRENT_PRIVACY_VERSION = 8' functions/src/policyVersions.ts   'Functions uses current Privacy version 8'
require_grep 'termsVersion: 7, privacyVersion: 8' scripts/e2e-emulator.mjs   'emulator acceptance uses current policy versions'
require_grep "acceptedTermsVersion', 0\) == 7" firestore.rules   'Firestore rules require current Terms version 7'
require_grep "acceptedPrivacyVersion', 0\) == 8" firestore.rules   'Firestore rules require current Privacy version 8'
require_grep 'LegalDocumentId\.TERMS' app/src/main/kotlin/com/jaimesorrow/wiccan/ui/auth/SignInScreen.kt   'Terms are reachable before account creation'
require_grep 'LegalDocumentId\.CONTENT_SAFETY' app/src/main/kotlin/com/jaimesorrow/wiccan/ui/policy/PolicyAcceptanceScreen.kt   'policy gate exposes Content & Safety guidance'
require_grep 'onTermsClick' app/src/main/kotlin/com/jaimesorrow/wiccan/ui/paywall/PaywallScreen.kt   'paywall exposes Terms beside subscription offer'
require_grep 'onContentSafetyClick' app/src/main/kotlin/com/jaimesorrow/wiccan/ui/settings/SettingsScreen.kt   'Settings exposes permanent safety guidance'
require_grep 'onPotionSafetyClick' app/src/main/kotlin/com/jaimesorrow/wiccan/ui/settings/SettingsScreen.kt   'Settings exposes dedicated potion safety guidance'
require_grep '^# Google Play release compliance — Wiccan$' docs/PLAY_CONSOLE_READINESS.md   'Wiccan-specific Play compliance audit exists'

if [[ -f docs/PLAY_STORE_LISTING.md ]] && command -v python3 >/dev/null 2>&1; then
  if python3 - <<'PY'
import re
from pathlib import Path

text = Path("docs/PLAY_STORE_LISTING.md").read_text(encoding="utf-8")
app_name = re.search(r"\|\s*App name\s*\|\s*`([^`]+)`\s*\|", text)
short_m = re.search(r"### Short description\s*\n\s*\n((?:>.*\n?)+)", text)
full_m = re.search(r"### Full description\s*\n\s*\n((?:>.*\n?)+)", text)
if not (app_name and short_m and full_m):
    raise SystemExit("Missing store listing fields in docs/PLAY_STORE_LISTING.md")

def unwrap(block: str) -> str:
    lines = [line.lstrip("> ").rstrip() for line in block.strip().splitlines()]
    paragraphs = []
    cur = []
    for line in lines:
        if line == "":
            if cur:
                paragraphs.append(" ".join(cur))
                cur = []
        else:
            cur.append(line)
    if cur:
        paragraphs.append(" ".join(cur))
    return "\n\n".join(paragraphs)

name_val = app_name.group(1).strip()
short_val = unwrap(short_m.group(1))
full_val = unwrap(full_m.group(1))
assert 0 < len(name_val) <= 30, f"App name length {len(name_val)} > 30"
assert 0 < len(short_val) <= 80, f"Short description length {len(short_val)} > 80"
assert 0 < len(full_val) <= 4000, f"Full description length {len(full_val)} > 4000"
PY
  then
    pass 'Play Store listing fields stay within 30 / 80 / 4000 character limits'
  else
    fail 'Play Store listing fields stay within 30 / 80 / 4000 character limits'
  fi
fi

if grep -Fq 'https://wiccan.app/privacy' app/src/main/kotlin/com/jaimesorrow/wiccan/core/config/PolicyUrls.kt; then
  warn 'public legal/support URLs are placeholders; Play submission remains blocked'
else
  pass 'public legal/support URLs have been replaced and still require a live URL check'
fi

if git grep --cached -I -l -E -- '-----BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY-----|sk-(proj|ant)-[A-Za-z0-9_-]{20,}|gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|AKIA[0-9A-Z]{16}' -- . >/dev/null; then
  fail 'no private key material or obvious server API secret is committed'
else
  scan_status=$?
  if (( scan_status == 1 )); then
    pass 'no private key material or obvious server API secret is committed'
  else
    fail 'secret scan completed without errors'
  fi
fi

printf '\nResult: %d failure(s)\n' "$failures"
if (( failures > 0 )); then
  exit 1
fi
