runner_missing() {
  gh api "repos/$GITHUB_REPOSITORY/check-runs/$1/annotations" --jq '.[].message' \
    | grep 'The job was not acquired by Runner of type hosted' > /dev/null
}
