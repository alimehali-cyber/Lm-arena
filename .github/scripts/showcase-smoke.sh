#!/usr/bin/env bash
set -uo pipefail
# Cold build + install + the demo run needs a solid window on a fresh runner, but it must
# still end well inside the job cap so failures report annotations instead of a bare cancel;
# kill hard if Gradle wedges after TERM.
timeout -k 30s 1500 ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.alijafari.red.astronomy.ShowcaseSmokeTest -Pgravity.ci.tests=false --no-daemon 2>&1 | tee showcase-gradle.log
status=${PIPESTATUS[0]}
adb logcat -d -b crash > showcase-crash.log || true
exit "$status"
