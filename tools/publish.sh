#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C
num='(0|[1-9][0-9]{0,8})'
[[ "$TAG" =~ ^(DesktopKit|ScreenOff|CameraKit)-v$num\.$num\.$num(-beta\.$num)?$ ]] || { echo "Neplatný tag"; exit 1; }
app="${BASH_REMATCH[1]}"
inbox=$(mktemp -d)
trap 'rm -rf -- "$inbox"' EXIT
release=$(gh release view "$TAG" --repo "$REPO" --json isDraft,isPrerelease,publishedAt)
beta=false
if [[ "$TAG" == *-beta.* ]]; then beta=true; fi
jq -e --argjson beta "$beta" '.isDraft == false and .isPrerelease == $beta and .publishedAt != null' <<< "$release" >/dev/null
gh release download "$TAG" --repo "$REPO" --dir "$inbox" --pattern "$app.exe" --pattern updates.json --pattern updates.json.sig
git config user.name 'github-actions[bot]'
git config user.email '41898282+github-actions[bot]@users.noreply.github.com'
for attempt in 1 2 3 4 5; do
  git fetch --no-tags origin refs/heads/main
  git reset --hard FETCH_HEAD
  python3 tools/release.py publish --repo "$REPO" --tag "$TAG" --inbox "$inbox"
  git add -- "$app/"
  if git diff --cached --quiet; then exit 0; fi
  git commit -m "Update distribution manifest for $TAG"
  if git push origin HEAD:refs/heads/main; then exit 0; fi
  sleep "$attempt"
done
echo 'Manifest se nepodařilo zapsat. Zkontroluj oprávnění a znovu spusť workflow.'
exit 1
