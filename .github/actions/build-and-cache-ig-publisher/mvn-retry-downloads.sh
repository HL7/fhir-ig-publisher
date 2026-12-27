#!/bin/bash
# Run Maven with the given arguments, and run it again (3 times in all) if it fails because a download failed.
#
# Maven doesn't retry a download that is cut off part way, so one dropped connection fails the build. What was
# downloaded stays in the local repository, so running it again only downloads the rest. Any other failure (e.g. a
# compile error) isn't retried.
set -o pipefail

max_attempts=3
log=$(mktemp)
trap 'rm -f "$log"' EXIT

for (( attempt = 1; ; attempt++ )); do
  mvn "$@" 2>&1 | tee "$log"
  status=$?
  if [ $status -eq 0 ]; then
    exit 0
  fi
  if [ $attempt -ge $max_attempts ] || ! grep -F 'ERROR' "$log" | grep -qF 'Could not transfer artifact'; then
    exit $status
  fi
  echo "::warning::A Maven download failed (attempt $attempt of $max_attempts): trying again"
  sleep $(( attempt * ${RETRY_DELAY_SECONDS:-15} ))
done
