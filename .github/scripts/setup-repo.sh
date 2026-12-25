#!/usr/bin/env bash
set -euo pipefail

repo="${1:-$(gh repo view --json nameWithOwner --jq .nameWithOwner)}"
enforce_admins="${ENFORCE_ADMINS:-true}"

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

for name in VELOR_BFF_PROD_URL VELOR_GOOGLE_WEB_CLIENT_ID_PROD \
  VELOR_LEGAL_TERMS_URL_PROD VELOR_LEGAL_TERMS_VERSION_PROD \
  VELOR_LEGAL_PRIVACY_URL_PROD VELOR_LEGAL_PRIVACY_VERSION_PROD \
  VELOR_FIREBASE_WEB_API_KEY_PROD VELOR_FIREBASE_WEB_APPLICATION_ID_PROD \
  VELOR_FIREBASE_WEB_PROJECT_ID_PROD VELOR_FIREBASE_WEB_MEASUREMENT_ID_PROD \
  VELOR_APPCHECK_RECAPTCHA_SITE_KEY_PROD GCP_PROJECT_NUMBER; do
  if [[ -n "${!name:-}" ]]; then
    gh variable set "$name" --repo "$repo" --body "${!name}"
  fi
done

echo "Repository variables:"
gh variable list --repo "$repo"
for environment in beta production; do
  echo "Secrets of environment $environment (see DOCUMENTATION.md, section 17):"
  gh secret list --repo "$repo" --env "$environment"
done
echo "Dependabot secrets (PACKAGES_READ_TOKEN is required):"
gh secret list --repo "$repo" --app dependabot
