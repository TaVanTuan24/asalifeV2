#!/usr/bin/env bash
# Host verification for AsaLife through Sprint 9 weekly schedule.
# Honors a working JAVA_HOME and ANDROID_HOME. A set-but-missing path
# falls back to the machine-local JDK 21 and Android SDK.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

# An empty JAVA_HOME must not resolve to /bin/java and skip the fallback.
if [[ ( -z "${JAVA_HOME:-}" || ! -x "${JAVA_HOME}/bin/java" ) && -x "${HOME}/.local/opt/jdk21/bin/java" ]]; then
  export JAVA_HOME="${HOME}/.local/opt/jdk21"
fi
if [[ ! -d "${ANDROID_HOME:-}" && -d "${HOME}/android-sdk" ]]; then
  export ANDROID_HOME="${HOME}/android-sdk"
fi
if [[ -n "${ANDROID_HOME:-}" && ! -d "${ANDROID_SDK_ROOT:-}" ]]; then
  export ANDROID_SDK_ROOT="${ANDROID_HOME}"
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
  if [[ -f androidApp/build/outputs/apk/debug/androidApp-universal-debug.apk ]]; then
    cp -a androidApp/build/outputs/apk/debug/androidApp-universal-debug.apk "$dest/apk/"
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
  rm -rf -- "$dest"
  mkdir -p "$dest"
  copy_tree shared/build/test-results/testAndroidHostTest "$dest/shared-junit"
  copy_tree shared/build/reports/tests/testAndroidHostTest "$dest/shared-html"
  copy_tree androidApp/build/test-results/testDebugUnitTest "$dest/androidApp-junit"
  copy_tree androidApp/build/reports/tests/testDebugUnitTest "$dest/androidApp-html"
  copy_tree androidApp/build/outputs/roborazzi "$dest/roborazzi"
  copy_tree androidApp/build/test-results/roborazzi "$dest/roborazzi-results"
}

# Every zone must test the same commit and tracked files: a branch switch or edit mid-run
# would otherwise mix archives from different trees under one PASS.
tree_state() {
  if git rev-parse --git-dir > /dev/null 2>&1; then
    printf '%s %s' "$(git rev-parse HEAD)" "$(git status --porcelain --untracked-files=no | git hash-object --stdin)"
  fi
}
START_TREE="$(tree_state)"
check_tree() {
  if [[ "$(tree_state)" != "$START_TREE" ]]; then
    echo "VERIFY: INVALID - HEAD or tracked files changed during verify (started at ${START_TREE%% *})" >&2
    exit 1
  fi
}

on_exit() {
  local code=$?
  preserve_build_evidence || true
  exit "$code"
}
trap on_exit EXIT

echo "Checking synced runtime assets against the whitelist"
bash scripts/sync-assets.sh --check
( cd scripts && python3 test_check_apk_contents.py )

for notice in \
  third_party/live2d/LICENSE.md \
  third_party/live2d/NOTICE.md \
  docs/THIRD_PARTY_NOTICES.md \
  docs/live2d.md \
  docs/plans/SPRINT_6_LIVE2D_PLAN.md \
  androidApp/src/main/assets/live2d/hiyori/LICENSE_NOTICE.md \
  androidApp/src/main/assets/live2d/asa/LICENSE_NOTICE.md \
  docs/api/chat-v1.yaml \
  server/README.md \
  third_party/live2d/CubismSdkForJava-5-r.5/Core/android/Live2DCubismCore.aar
do
  if [[ ! -f "$notice" ]]; then
    echo "missing Live2D file: $notice" >&2
    exit 1
  fi
done
if find androidApp third_party/live2d \( -name CMakeLists.txt -o -name '*.cpp' -o -name '*.c' \) | grep -q .; then
  echo "Live2D must not add CMake or JNI sources" >&2
  exit 1
fi
echo "LIVE2D CORE: PRESENT"

echo "Running build, server tests, Android lint, and debug assemble"
./gradlew --no-daemon build :server:test :androidApp:assembleDebug :androidApp:assembleRelease :androidApp:checkApkContents :androidApp:checkApkContentsRelease
preserve_build_evidence
check_tree
if [[ ! -f androidApp/build/outputs/apk/debug/androidApp-universal-debug.apk ]]; then
  echo "Debug APK was not produced" >&2
  exit 1
fi
echo "BUILD + LINT + ASSEMBLE DEBUG: PASS"

parse_zone() {
  local zone="$1"
  local slug
  slug="$(zone_slug "$zone")"
  python3 - "${EVIDENCE}/${slug}" "$zone" "$ROOT/scripts/required-tests.txt" <<'PY'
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
    "eleventhAlarm_isRejectedByTheRepository_andRowsSurviveReopen",
    "snooze_stopsAtThree_andTimeoutNeedsTenMinutes",
    "dismissWithinThreeSnoozes_pays_andAFourthSnoozeDoesNot",
    "leadTime_allowsExactlyFiveMinutes",
    "migrationTestHelper_validatesSchema5_andKeepsV4Rows",
    "migrationTestHelper_validatesSchema6_andKeepsV5Rows",
    "defaultsOff_roundTripsPlacement_andLeavesTheLedgerAlone",
    "enableConsentAndService_showTheBubble",
    "outOfOrderEvents_areIgnoredAndLogged",
    "landscapeAnchor_restoresInsideAPortraitSafeArea",
    "changingSize_keepsTheSavedEdge",
    "toggleWithoutPermission_opensConsentOnce_andLaterKeepsTheBubbleOff",
    "overflowRefund_clampsAndStillOpensAtVersion5",
    "reschedule_afterTimeAndZoneChange_isIdempotent",
    "fire_armsTheNextOccurrence_andOneShotIsCancelled",
    "dismissDuringPendingSnooze_paysOnce",
    "lockedBoot_journalsAMissAndArmsTheNextDay",
    "dismissTenTimes_paysOnce_andFiftySnoozesPayNothing",
    "spriteScale_eightEighty_usesFractionalFitBelowTwo",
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
    "alarmList_lightAndDark_matchGoldens",
    "exactConsent_lightAndDark_matchGoldens",
    "ringing_lightAndDark_matchGoldens",
    "character_1080x880_usesFractionalScale",
    "exactPermission_usesSetAlarmClock_andDenialUsesATenMinuteWindow",
    "service_startsInTheMediaPlaybackForeground_andDismissStopsIt",
    "manifest_asksForExactAlarmConsent_andHasNoWorkaroundPermissions",
    "createAndDelete_updatesTheList",
    "lockedBootAndQuickBoot_rearmWithoutOpeningTheDatabase",
    "lockedRingAndDismiss_payOnceAfterUnlock",
    "unlockThenImmediateDismiss_paysOnce",
    "dismissWhileSnoozed_cancelsTheSnoozePendingIntent",
    "lockedRingingUi_showsTheTimeAndHidesTheLabel",
    "chime_isCopiedIntoDeviceProtectedStorage",
    "timeout_usesExactWhileIdle_andNotAlarmClock",
    "lockedCopy_hidesTheLabel_andInsistentFallbackCancels",
    "notificationPermissionDenied_doesNotPost_andSchedulingStillWorks",
    "timeChange_replacesAPendingInexactAlarm",
    "alarmList_empty_lightAndDark_matchGoldens",
    "ringing_largeFont_lightAndDark_matchGoldens",
    "overlayConsent_lightAndDark_matchGoldens",
    "overlayConsent_largeFont_lightAndDark_matchGoldens",
    "settingsFloating_lightAndDark_matchGoldens",
    "bubblePanel_lightAndDark_matchGoldens",
    "bubbleSizes_lightAndDark_matchGoldens",
    "manifest_declaresSpecialUseOverlay_andNoAccessibilityService",
    "addView_usesOverlayTypeAndPassesOutsideTouches_andRemoveViewRunsOnDestroy",
    "bootAndPackageReplaced_doNotStartTheBubbleEvenWhenItIsEnabled",
    "tapsAndQuickActions_doNotChangeWalletTransactionsOrBalance",
    "serviceBubbleTapAndQuickActions_doNotChangeWalletTransactionsOrBalance",
    "queuedDrag_afterHide_doesNotReattach",
    "processStartHides_processStopShows_andAManualHideStaysHidden",
    "channel_isLowAndOngoing_withStopAndShowActions",
    "panel_hasTheFiveActionsInDecisionOrder",
    "bubbleRoute_opensQuestsAlarmsAndHome_andIgnoresUnknown",
}
COMMON_CLASSES = {
    "io.github.tavantuan24.asalife.domain.time.TimeEnvironmentTest",
    "io.github.tavantuan24.asalife.art.AssetCatalogTest",
    "io.github.tavantuan24.asalife.platform.UnsupportedPlatformAdaptersTest",
    "io.github.tavantuan24.asalife.feature.home.HomeViewModelTest",
    "io.github.tavantuan24.asalife.art.AsaAnimationStateMachineTest",
    "io.github.tavantuan24.asalife.art.AsaMotionTest",
    "io.github.tavantuan24.asalife.feature.home.LocalAsaDialogueTest",
    "io.github.tavantuan24.asalife.feature.inventory.InventoryViewModelTest",
    "io.github.tavantuan24.asalife.feature.shop.ShopViewModelTest",
    "io.github.tavantuan24.asalife.feature.quest.QuestsViewModelTest",
    "io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachineTest",
    "io.github.tavantuan24.asalife.domain.alarm.DirectBootPlannerTest",
    "io.github.tavantuan24.asalife.domain.alarm.AlarmRewardPolicyTest",
    "io.github.tavantuan24.asalife.domain.alarm.NextTriggerCalculatorTest",
    "io.github.tavantuan24.asalife.domain.alarm.MissedAlarmDetectorTest",
    "io.github.tavantuan24.asalife.domain.overlay.FloatingAsaStateMachineTest",
    "io.github.tavantuan24.asalife.domain.overlay.BubblePositionTest",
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
    pairs = set()
    for case in cases:
        name = case.attrib.get("name", "")
        classname = case.attrib.get("classname", "")
        names.add(name)
        classes.add(classname)
        pairs.add(classname + "|" + name)
        if case.find("failure") is not None:
            failures += 1
        if case.find("error") is not None:
            errors += 1
        if case.find("skipped") is not None:
            skipped += 1
    return len(cases), failures, errors, skipped, names, classes, pairs

required_shared = set()
required_app = set()
for line in Path(sys.argv[3]).read_text().splitlines():
    kind, pair = line.split(" ", 1)
    if kind == "shared":
        required_shared.add(pair)
    elif kind == "app":
        required_app.add(pair)

shared_cases = leaf_cases(zone_dir / "shared-junit")
app_cases = leaf_cases(zone_dir / "androidApp-junit")
shared_n, shared_f, shared_e, shared_s, shared_names, shared_classes, shared_pairs = tally(shared_cases)
app_n, app_f, app_e, app_s, app_names, _app_classes, app_pairs = tally(app_cases)

problems = []
if shared_n == 0 or app_n == 0:
    problems.append("a module reported zero tests")
if shared_n < 564:
    problems.append(f"shared tests {shared_n} < 564")
if app_n < 544:
    problems.append(f"androidApp tests {app_n} < 544")
missing_common = sorted(COMMON_CLASSES - shared_classes)
if missing_common:
    problems.append("shared results omitted common tests: " + ", ".join(missing_common))
missing_shared_names = sorted(REQUIRED_SHARED - shared_names)
missing_app_names = sorted(REQUIRED_APP - app_names)
missing_shared_pairs = sorted(required_shared - shared_pairs)
missing_app_pairs = sorted(required_app - app_pairs)
if missing_shared_names:
    problems.append("missing shared methods: " + ", ".join(missing_shared_names))
if missing_app_names:
    problems.append("missing app methods: " + ", ".join(missing_app_names))
if missing_shared_pairs:
    problems.append("missing shared tests: " + ", ".join(missing_shared_pairs))
if missing_app_pairs:
    problems.append("missing app tests: " + ", ".join(missing_app_pairs))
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
  rm -rf -- "${EVIDENCE}/$(zone_slug "${TZ}")"
  clear_test_results
  set +e
  ./gradlew --no-daemon :shared:testAndroidHostTest :androidApp:testDebugUnitTest "-PtestTz=${TZ}" --rerun-tasks
  code=$?
  set -e
  if [[ "$code" -ne 0 ]]; then
    preserve_zone "${TZ}" || true
    exit "$code"
  fi
  preserve_zone "${TZ}"
  check_tree
  parse_zone "${TZ}"
done

echo "VERIFY: PASS"

