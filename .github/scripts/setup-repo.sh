#!/usr/bin/env bash
set -euo pipefail

repo="${1:-$(gh repo view --json nameWithOwner --jq .nameWithOwner)}"
enforce_admins="${ENFORCE_ADMINS:-true}"

gh label create beta --repo "$repo" --color FBCA04 \
  --description "Publish a beta build after merge" --force

gh api -X PUT "repos/$repo/environments/beta" --silent

if [[ -n "${PRODUCTION_REVIEWER:-}" ]]; then
  reviewer_id="$(gh api "users/$PRODUCTION_REVIEWER" --jq .id)"
  gh api -X PUT "repos/$repo/environments/production" --silent --input - <<JSON
{"reviewers":[{"type":"User","id":$reviewer_id}],"prevent_self_review":false}
JSON
else
  gh api -X PUT "repos/$repo/environments/production" --silent
fi

gh api -X PUT "repos/$repo/branches/main/protection" --silent --input - <<JSON
{
  "required_status_checks": {"strict": true, "contexts": ["CI OK"]},
  "enforce_admins": $enforce_admins,
  "required_pull_request_reviews": {"required_approving_review_count": 0},
  "restrictions": null,
  "required_linear_history": true,
  "allow_force_pushes": false,
  "allow_deletions": false,
  "required_conversation_resolution": true
}
JSON
