#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "$0")/.."
if [[ -n "${JAVA_HOME:-}" ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
mkdir -p logs
./gradlew --no-daemon --max-workers=4 "$@" 2>&1 | tee "logs/$(date +%Y%m%d-%H%M%S)-gradle.log"
