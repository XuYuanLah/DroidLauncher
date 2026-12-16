#!/usr/bin/env bash
# Runs ./gradlew with the given arguments. When it fails because a dependency could not be
# downloaded (Maven Central sometimes answers CI runners with 429 Too Many Requests), it waits and
# tries again, up to three times. Any other failure, such as a compile error, fails at once.
set -u
for attempt in 1 2 3; do
  ./gradlew "$@" 2>&1 | tee gradle-attempt.log
  status=${PIPESTATUS[0]}
  if [ "$status" -eq 0 ]; then
    exit 0
  fi
  if ! grep -qE "status code 429|Could not resolve all (files|dependencies)|Could not GET" gradle-attempt.log; then
    exit "$status"
  fi
  if [ "$attempt" -lt 3 ]; then
    echo "::warning::Dependency download failed (attempt $attempt of 3); retrying in 60 s"
    sleep 60
  fi
done
exit "$status"
