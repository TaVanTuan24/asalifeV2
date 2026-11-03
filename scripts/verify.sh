#!/usr/bin/env bash
# Host verification for AsaLife Sprint 0.
# Honors an existing JAVA_HOME and ANDROID_HOME. Fills them only when unset.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if [[ -z "${JAVA_HOME:-}" && -x "${HOME}/.local/opt/jdk21/bin/java" ]]; then
  export JAVA_HOME="${HOME}/.local/opt/jdk21"
fi
if [[ -z "${ANDROID_HOME:-}" && -d "${HOME}/android-sdk" ]]; then
  export ANDROID_HOME="${HOME}/android-sdk"
fi
if [[ -n "${JAVA_HOME:-}" ]]; then
  export PATH="${JAVA_HOME}/bin:${PATH}"
fi

if [[ -z "${JAVA_HOME:-}" || ! -x "${JAVA_HOME}/bin/java" ]]; then
  echo "JAVA_HOME must point at a JDK (21) before running scripts/verify.sh" >&2
  exit 1
fi
if [[ -z "${ANDROID_HOME:-}" || ! -d "${ANDROID_HOME}" ]]; then
  echo "ANDROID_HOME must point at an Android SDK before running scripts/verify.sh" >&2
  exit 1
fi

EVIDENCE="${ROOT}/build/verification"
mkdir -p "$EVIDENCE"

copy_tree() {
  local src="$1"
  local dest="$2"
  if [[ -d "$src" ]]; then
    mkdir -p "$dest"
    cp -a "$src/." "$dest/"
  fi
}

preserve_build_evidence() {
  local dest="${EVIDENCE}/build"
  mkdir -p "$dest/lint" "$dest/apk" "$dest/androidApp-reports"
  if compgen -G "androidApp/build/reports/lint-results*" > /dev/null; then
    cp -a androidApp/build/reports/lint-results* "$dest/lint/" || true
  fi
  if [[ -d androidApp/build/reports ]]; then
    cp -a androidApp/build/reports/. "$dest/androidApp-reports/" || true
  fi
  if [[ -f androidApp/build/outputs/apk/debug/androidApp-debug.apk ]]; then
    cp -a androidApp/build/outputs/apk/debug/androidApp-debug.apk "$dest/apk/"
  fi
}

zone_slug() {
  printf '%s' "$1" | tr '/' '_'
}

clear_test_results() {
  rm -rf \
    shared/build/test-results/testAndroidHostTest \
    shared/build/reports/tests/testAndroidHostTest \
    androidApp/build/test-results/testDebugUnitTest \
    androidApp/build/reports/tests/testDebugUnitTest \
    androidApp/build/outputs/roborazzi \
    androidApp/build/test-results/roborazzi
}

preserve_zone() {
  local zone="$1"
  local slug
  slug="$(zone_slug "$zone")"
  local dest="${EVIDENCE}/${slug}"
  mkdir -p "$dest"
  copy_tree shared/build/test-results/testAndroidHostTest "$dest/shared-junit"
  copy_tree shared/build/reports/tests/testAndroidHostTest "$dest/shared-html"
  copy_tree androidApp/build/test-results/testDebugUnitTest "$dest/androidApp-junit"
  copy_tree androidApp/build/reports/tests/testDebugUnitTest "$dest/androidApp-html"
  copy_tree androidApp/build/outputs/roborazzi "$dest/roborazzi"
  copy_tree androidApp/build/test-results/roborazzi "$dest/roborazzi-results"
}

on_exit() {
  local code=$?
  preserve_build_evidence || true
  exit "$code"
}
trap on_exit EXIT

echo "Running build, Android lint, and debug assemble"
./gradlew --no-daemon build :androidApp:assembleDebug
preserve_build_evidence
if [[ ! -f androidApp/build/outputs/apk/debug/androidApp-debug.apk ]]; then
  echo "Debug APK was not produced" >&2
  exit 1
fi
echo "BUILD + LINT + ASSEMBLE DEBUG: PASS"

parse_zone() {
  local zone="$1"
  local slug
  slug="$(zone_slug "$zone")"
  python3 - "${EVIDENCE}/${slug}" "$zone" <<'PY'
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

zone_dir = Path(sys.argv[1])
zone = sys.argv[2]

REQUIRED_SHARED = {
    "snapshot_mapsInstantToEachLocalCalendarDate",
    "snapshot_usesNewZoneAfterProviderChanges",
    "snapshot_handlesLeapDayAndYearBoundary",
    "snapshot_handlesDstTransitionWithoutAdding24Hours",
    "snapshot_readsClockAndZoneExactlyOnce",
    "allFiveExpressions_haveDistinctStableKeys",
    "unknownExpressionKey_fallsBackToIdle",
    "unknownOutfitAndAccessory_useSafeLayers",
    "alarm_returnsUnsupportedAndCancelIsSafe",
    "overlay_isUnavailableAndDisableIsSafe",
    "speech_returnsUnsupportedAndStopIsSafe",
    "chat_returnsUnsupportedWithoutNetwork",
    "loading_thenShowsRepositoryProfileAndBalance",
    "initializationFailure_thenRetryRecovers",
    "missingProfile_showsEmptyAndCancellationIsNotAnError",
    "freshDatabase_seedsProfileAndFiftyCoinGift",
    "initializingTenTimes_keepsGiftIdTimestampAndBalance",
    "closeAndReopen_preservesProfileGiftAndDerivedBalance",
    "concurrentInitializers_createOneProfileAndOneGift",
    "giftInsertFailure_rollsBackProfileAndRetrySeedsOnce",
    "ledger_rejectsDuplicateGiftKeyAndUnknownUser",
    "homeBalance_isSumOfPersistedHistory",
    "schemaV1_containsTwoTablesAndNoBalanceColumn",
    "testProcess_honorsRequestedTimezone",
    "productionProvider_tracksProcessTimezone",
}
REQUIRED_APP = {
    "launch_showsPersistedProfileFiftyCoinsAndAsa",
    "activityRecreation_keepsProfileAndSingleGift",
    "fourTabs_showVietnameseScreensWithoutDuplicateEntries",
    "tabSwitch_restoresSavedDestinationState",
    "alarmBack_returnsToExistingHome",
    "settingsBack_returnsToExistingHome",
    "backFromOtherTab_returnsHomeThenExits",
    "home_light_matchesGolden",
    "home_darkLargeFont_matchesGolden",
    "fiveExpressions_lightAndDark_matchGoldens",
    "appTestProcessAndProductionProvider_honorRequestedTimezone",
}
COMMON_CLASSES = {
    "io.github.tavantuan24.asalife.domain.time.TimeEnvironmentTest",
    "io.github.tavantuan24.asalife.art.AssetCatalogTest",
    "io.github.tavantuan24.asalife.platform.UnsupportedPlatformAdaptersTest",
    "io.github.tavantuan24.asalife.feature.home.HomeViewModelTest",
}

def leaf_cases(directory: Path):
    files = sorted(directory.glob("TEST-*.xml"))
    if not files:
        raise SystemExit(f"missing JUnit XML in {directory}")
    cases = []
    for path in files:
        root = ET.parse(path).getroot()
        suites = [root] if root.tag == "testsuite" else list(root.findall("testsuite"))
        for suite in suites:
            nested = suite.findall("testsuite")
            own = suite.findall("testcase")
            if nested and not own:
                continue
            cases.extend(own)
    return cases

def tally(cases):
    failures = errors = skipped = 0
    names = set()
    classes = set()
    for case in cases:
        names.add(case.attrib.get("name", ""))
        classes.add(case.attrib.get("classname", ""))
        if case.find("failure") is not None:
            failures += 1
        if case.find("error") is not None:
            errors += 1
        if case.find("skipped") is not None:
            skipped += 1
    return len(cases), failures, errors, skipped, names, classes

shared_cases = leaf_cases(zone_dir / "shared-junit")
app_cases = leaf_cases(zone_dir / "androidApp-junit")
shared_n, shared_f, shared_e, shared_s, shared_names, shared_classes = tally(shared_cases)
app_n, app_f, app_e, app_s, app_names, _app_classes = tally(app_cases)

problems = []
if shared_n == 0 or app_n == 0:
    problems.append("a module reported zero tests")
if shared_n < 25:
    problems.append(f"shared tests {shared_n} < 25")
if app_n < 11:
    problems.append(f"androidApp tests {app_n} < 11")
missing_common = sorted(COMMON_CLASSES - shared_classes)
if missing_common:
    problems.append("shared results omitted common tests: " + ", ".join(missing_common))
missing_shared = sorted(REQUIRED_SHARED - shared_names)
missing_app = sorted(REQUIRED_APP - app_names)
if missing_shared:
    problems.append("missing shared methods: " + ", ".join(missing_shared))
if missing_app:
    problems.append("missing app methods: " + ", ".join(missing_app))
failures = shared_f + app_f
errors = shared_e + app_e
skipped = shared_s + app_s
if failures or errors or skipped:
    problems.append(f"failures={failures} errors={errors} skipped={skipped}")
if problems:
    print(f"TZ {zone} INVALID: " + "; ".join(problems), file=sys.stderr)
    sys.exit(1)
print(f"TZ {zone}: shared={shared_n}, androidApp={app_n}, failures=0, errors=0, skipped=0")
PY
}

for TZ in UTC Asia/Saigon America/Los_Angeles; do
  echo "Running host tests for ${TZ}"
  clear_test_results
  ./gradlew --no-daemon :shared:testAndroidHostTest :androidApp:testDebugUnitTest "-PtestTz=${TZ}" --rerun-tasks
  preserve_zone "${TZ}"
  parse_zone "${TZ}"
done

echo "VERIFY: PASS"

