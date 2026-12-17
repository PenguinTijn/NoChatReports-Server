#!/usr/bin/env bash
# Publishes the staged jars (dist/*.jar) as a mirrored release on a
# Gitea/Forgejo-compatible API. Used by the release job to mirror the primary
# Gitea release onto GitHub and Codeberg, driven purely by environment:
#
#   MIRROR_API          API base of the target host
#                       (https://api.github.com / https://codeberg.org/api/v1)
#   MIRROR_UPLOAD_API   asset-upload base
#                       (https://uploads.github.com / https://codeberg.org/api/v1)
#   MIRROR_REPOSITORY   owner/name on the target host
#   MIRROR_TOKEN        token with release contents access on the target host
#   RELEASE_TAG         optional; falls back to GITHUB_REF_NAME
#   NAME                optional; defaults to NoChatReports-Server
#   RELEASE_DESCRIPTION optional; short description line for the release body
set -euo pipefail

if [ -z "${MIRROR_TOKEN:-}" ]; then
  echo "::error::Mirror token secret is missing (host: ${MIRROR_API:-unset})."
  exit 1
fi
if [ -z "${MIRROR_REPOSITORY:-}" ]; then
  echo "::error::Mirror repository variable is missing (host: ${MIRROR_API})."
  exit 1
fi
if [ ! -d dist ] || [ -z "$(find dist -name '*.jar' -print -quit)" ]; then
  echo "::error::No jars staged in dist/ for the mirror release."
  exit 1
fi

tag="${RELEASE_TAG:-${GITHUB_REF_NAME:-}}"
description="${RELEASE_DESCRIPTION:-Prevent chat reporting by removing chat signatures and keep your server Safe for No-Chat-Reports clients.}"

mirror_link=""
if [ -n "${GITHUB_SERVER_URL:-}" ] && [ -n "${GITHUB_REPOSITORY:-}" ]; then
  mirror_link="

Mirrored from the primary release: ${GITHUB_SERVER_URL}/${GITHUB_REPOSITORY}/releases/tag/${tag}"
fi
notes="${description}${mirror_link}"

echo "Mirroring ${tag} to ${MIRROR_REPOSITORY} (${MIRROR_API})"

# The release title is the tag itself (e.g. v0.1.2); the project identity
# stays in the release body/notes.
payload="$(python3 -c 'import json,sys; print(json.dumps({
    "tag_name": sys.argv[1],
    "name": sys.argv[1],
    "body": sys.argv[2],
    "draft": False,
    "prerelease": False}))' "${tag}" "${notes}")"

create_status="$(curl -sS -o create-response.json -w '%{http_code}' -X POST \
  -H "Authorization: token ${MIRROR_TOKEN}" \
  -H "Content-Type: application/json" \
  -d "${payload}" "${MIRROR_API}/repos/${MIRROR_REPOSITORY}/releases")"
if [ "${create_status}" -lt 200 ] || [ "${create_status}" -ge 300 ]; then
  # Re-publishing an existing tag must not fail: fall back to the release
  # that already exists on the mirror.
  find_status="$(curl -sS -o create-response.json -w '%{http_code}' \
    -H "Authorization: token ${MIRROR_TOKEN}" \
    "${MIRROR_API}/repos/${MIRROR_REPOSITORY}/releases/tags/${tag}")"
  if [ "${find_status}" -lt 200 ] || [ "${find_status}" -ge 300 ]; then
    echo "::error::Failed to create the mirror release (HTTP ${create_status}) and none exists for the tag (HTTP ${find_status}):"
    cat create-response.json
    exit 1
  fi
  echo "A mirror release already exists for ${tag}; reusing it."
fi
release_id="$(python3 -c 'import sys,json; print(json.load(sys.stdin)["id"])' < create-response.json)"
echo "Mirror release id: ${release_id}"

# Every jar staged for the primary release gets mirrored. A repeated run
# removes a same-name asset first so re-uploads never collide.
uploaded=0
for jar in dist/*.jar; do
  asset_name="$(basename "${jar}")"
  existing_asset_id="$(curl -sS -H "Authorization: token ${MIRROR_TOKEN}" \
    "${MIRROR_API}/repos/${MIRROR_REPOSITORY}/releases/${release_id}/assets" \
    | python3 -c 'import json,sys;
name = sys.argv[1]
for asset in json.load(sys.stdin):
    if asset.get("name") == name:
        print(asset["id"])
        break' "${asset_name}")"
  if [ -n "${existing_asset_id}" ]; then
    delete_status="$(curl -sS -o /dev/null -w '%{http_code}' -X DELETE \
      -H "Authorization: token ${MIRROR_TOKEN}" \
      "${MIRROR_API}/repos/${MIRROR_REPOSITORY}/releases/${release_id}/assets/${existing_asset_id}")"
    if [ "${delete_status}" -lt 200 ] || [ "${delete_status}" -ge 300 ]; then
      echo "::error::Failed to remove the stale asset ${asset_name} (HTTP ${delete_status}):"
      exit 1
    fi
    echo "Replaced the existing asset ${asset_name}."
  fi
  asset_status="$(curl -sS -o upload-response.json -w '%{http_code}' -X POST \
    -H "Authorization: token ${MIRROR_TOKEN}" \
    -H "Content-Type: application/octet-stream" \
    --data-binary "@${jar}" \
    "${MIRROR_UPLOAD_API}/repos/${MIRROR_REPOSITORY}/releases/${release_id}/assets?name=${asset_name}")"
  if [ "${asset_status}" -lt 200 ] || [ "${asset_status}" -ge 300 ]; then
    echo "::error::Failed to upload ${asset_name} (HTTP ${asset_status}):"
    cat upload-response.json
    exit 1
  fi
  uploaded=$((uploaded + 1))
  echo "ok: ${asset_name}"
done

expected="$(find dist -name '*.jar' | wc -l)"
if [ "${uploaded}" -ne "${expected}" ]; then
  echo "::error::Expected to upload ${expected} jars, uploaded ${uploaded}."
  exit 1
fi
echo "Mirrored ${uploaded} jars to ${MIRROR_REPOSITORY}."
