#!/usr/bin/env bash
set -uo pipefail
# Cold build + install + the demo run needs more than 12 minutes on a fresh runner;
# kill hard if Gradle wedges after TERM so the job can still report instead of hanging.
timeout -k 30s 2400 ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.alijafari.red.astronomy.ShowcaseSmokeTest -Pgravity.ci.tests=false --no-daemon 2>&1 | tee showcase-gradle.log
status=${PIPESTATUS[0]}
adb logcat -d -b crash > showcase-crash.log || true
exit "$status"
