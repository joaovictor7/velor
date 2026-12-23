#!/usr/bin/env bash
set -euo pipefail

source "$(dirname "$0")/runner-missing.sh"

sha="$1"
shift
max_attempts="${MAX_ATTEMPTS:-8}"
deadline=$((SECONDS + WAIT_SECONDS))

while ((SECONDS < deadline)); do
  pending=()
  for name in "$@"; do
    state="$(gh api -X GET "repos/$GITHUB_REPOSITORY/commits/$sha/check-runs" -f check_name="$name" \
      --jq '.check_runs | sort_by(.id) | last
        | "\(.id // "-") \(.status // "-") \(.conclusion // "-") \(.details_url // "" | capture("runs/(?<run>[0-9]+)").run // "-")"')"
    read -r id status conclusion run_id <<< "$state"
    if [[ "$status" != "completed" ]]; then
      pending+=("$name")
    elif [[ "$conclusion" != "success" && "$conclusion" != "skipped" ]]; then
      if runner_missing "$id" \
        && (($(gh api "repos/$GITHUB_REPOSITORY/actions/runs/$run_id" --jq .run_attempt) < max_attempts)); then
        pending+=("$name")
      else
        echo "::error::Check '$name' of $sha finished as $conclusion"
        exit 1
      fi
    fi
  done
  if ((${#pending[@]} == 0)); then
    exit 0
  fi
  echo "Waiting for: ${pending[*]}"
  sleep 30
done

echo "::error::Timed out waiting for the checks of $sha"
exit 1
