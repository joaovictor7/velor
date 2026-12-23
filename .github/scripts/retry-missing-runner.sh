#!/usr/bin/env bash
set -euo pipefail

run_id="$1"
max_attempts="${MAX_ATTEMPTS:-8}"
run_url="repos/$GITHUB_REPOSITORY/actions/runs/$run_id"

field() {
  gh api "$run_url" --jq "$1"
}

runner_missing() {
  gh api "repos/$GITHUB_REPOSITORY/check-runs/$1/annotations" --jq '.[].message' \
    | grep 'The job was not acquired by Runner of type hosted' > /dev/null
}

only_missing_runners() {
  local jobs id steps found=false
  jobs="$(gh api --paginate "$run_url/jobs?filter=latest&per_page=100" \
    --jq '.jobs[]
      | select(.name != "CI OK")
      | select(.conclusion == "failure" or .conclusion == "cancelled" or .conclusion == "timed_out")
      | "\(.id) \(.steps | length)"')"
  while read -r id steps; do
    [[ -z "$id" ]] && continue
    ((steps == 0)) && runner_missing "$id" || return 1
    found=true
  done <<< "$jobs"
  [[ "$found" == "true" ]]
}

superseded() {
  [[ "$(field .event)" == "pull_request" ]] || return 1
  local latest
  latest="$(gh api -X GET "repos/$GITHUB_REPOSITORY/actions/workflows/$(field .workflow_id)/runs" \
    -f branch="$(field .head_branch)" -f event=pull_request -f per_page=1 --jq '.workflow_runs[0].id')"
  [[ "$latest" != "$run_id" ]]
}

while true; do
  while [[ "$(field .status)" != "completed" ]]; do
    sleep 60
  done
  attempt="$(field .run_attempt)"
  if [[ "$(field .conclusion)" == "success" ]]; then
    echo "Run succeeded on attempt $attempt"
    exit 0
  fi
  if ! only_missing_runners; then
    echo "Attempt $attempt did not fail only for lack of a hosted runner; nothing to retry"
    exit 0
  fi
  if ((attempt >= max_attempts)); then
    echo "::error::No hosted runner after $attempt attempts"
    exit 1
  fi
  sleep 120
  if superseded; then
    echo "A newer run exists for this pull request; not retrying"
    exit 0
  fi
  if (($(field .run_attempt) == attempt)); then
    echo "Retrying failed jobs after attempt $attempt"
    gh api -X POST "$run_url/rerun-failed-jobs" --silent
    while (($(field .run_attempt) == attempt)); do
      sleep 15
    done
  fi
done
