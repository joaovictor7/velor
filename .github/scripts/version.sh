#!/usr/bin/env bash
set -euo pipefail

tag_pattern='^v([0-9]+)\.([0-9]+)\.([0-9]+)$'

if [[ "${GITHUB_REF_TYPE:-}" == "tag" ]]; then
  tag="$GITHUB_REF_NAME"
  if [[ ! "$tag" =~ $tag_pattern ]]; then
    echo "Tag '$tag' must look like v1.2.3" >&2
    exit 1
  fi
  version_name="${BASH_REMATCH[1]}.${BASH_REMATCH[2]}.${BASH_REMATCH[3]}"
else
  tag="$(git describe --tags --match 'v[0-9]*' --abbrev=0 2>/dev/null || true)"
  version_name=""
  if [[ "$tag" =~ $tag_pattern ]]; then
    version_name="${BASH_REMATCH[1]}.${BASH_REMATCH[2]}.$((BASH_REMATCH[3] + 1))"
  fi
fi

if [[ -n "$version_name" ]]; then
  echo "VELOR_VERSION_NAME=$version_name" >> "$GITHUB_ENV"
fi
echo "VELOR_VERSION_CODE=$(($(date +%s) / 60))" >> "$GITHUB_ENV"
