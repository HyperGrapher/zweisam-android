#!/usr/bin/env bash
# Writes what failed in a job for the comment in the pull request: summary.sh <job> <log>
set -uo pipefail
{
  echo "**$1**"
  echo
  grep -hE "^> Task .* FAILED|^e: |^error(\[|:)|^FAILED: " "$2" | sed "s#$GITHUB_WORKSPACE/##g" | sort -u | head -20 | sed 's/^/- `/; s/$/`/'
  grep -hE -A3 "What went wrong" "$2" | grep -vE "What went wrong|^--|^\s*$" | sort -u | head -10 | sed "s#$GITHUB_WORKSPACE/##g; s/^/- /"
  python3 .github/scripts/failed_tests.py | head -40
  echo
} > "summary-$1.md"
# Nothing known in there: the last lines say where it stopped.
if [ "$(grep -c '^-' "summary-$1.md")" = 0 ]; then
  { echo '```'; tail -5 "$2" | cut -c1-200; echo '```'; } >> "summary-$1.md"
fi
cat "summary-$1.md"
