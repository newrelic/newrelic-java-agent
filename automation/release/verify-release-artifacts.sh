#!/bin/bash
#
# Verifies release artifacts against the Sigstore-signed SHA256SUMS that publish_release.yml attaches to the GitHub release.
#
# Usage: verify-release-artifacts.sh [--complete] [--keep-going] <release-tag> <sums-dir> <artifact-dir>
#   release-tag   the release tag, e.g. vX.X.X
#   sums-dir      directory containing SHA256SUMS and SHA256SUMS.sigstore.json
#   artifact-dir  directory (searched recursively) containing the .jar, .pom and .zip files to verify
#   --complete    every file listed in SHA256SUMS must be present, with a Sigstore bundle and a PGP signature
#   --keep-going  keep checking the remaining artifacts after one fails, and print a "VERDICT <file> OK|FAIL" line for
#                 each. Without it the script stops at the first failure. A bad SHA256SUMS is always fatal.
#
# Exit codes: 0 verified, 1 usage error, 2 verification failed, 3 couldn't verify because of a problem with the
# environment (a missing tool or an unreachable PGP keyserver), which says nothing about the artifacts.
#
# Every .jar, .pom and .zip found in artifact-dir must be listed in SHA256SUMS with a matching hash and must have a
# build provenance attestation. Sigstore bundles (<file>.sigstore.json) and PGP signatures (<file>.asc) found next
# to an artifact are verified.
#
# Requires: sha256sum, sigstore (pipx install sigstore), gh (authenticated), gpg
#
# Environment overrides:
#   SIGNER_IDENTITY  expected Sigstore certificate identity (defaults to RELEASE_WORKFLOW_FILE at the release tag)
#   RELEASE_WORKFLOW_FILE  the workflow file that signs the release (defaults to publish_release.yml)
#   GITHUB_REPOSITORY  repository the release and attestations belong to (defaults to the repository of the current directory)
#   SIGNING_FINGERPRINTS_FILE  PGP keys accepted on .asc files (defaults to signing-fingerprints.txt next to this script)

SIGNING_FINGERPRINTS_FILE=${SIGNING_FINGERPRINTS_FILE:-$(dirname "$0")/signing-fingerprints.txt}
PGP_KEYSERVER=hkps://keyserver.ubuntu.com
SIGNER_OIDC_ISSUER=https://token.actions.githubusercontent.com

COMPLETE=false
KEEP_GOING=false
while [ "$1" = "--complete" ] || [ "$1" = "--keep-going" ]; do
  case "$1" in
    --complete) COMPLETE=true ;;
    --keep-going) KEEP_GOING=true ;;
  esac
  shift
done

if test $# -ne 3
  then
    echo "Usage: $0 [--complete] [--keep-going] release-tag sums-dir artifact-dir"
    exit 1
  fi

RELEASE_TAG=$1
SUMS_DIR=$2
ARTIFACT_DIR=$3
REPOSITORY=${GITHUB_REPOSITORY:-$(gh repo view --json nameWithOwner --jq .nameWithOwner 2> /dev/null)}
test -n "${REPOSITORY}" || { echo "Can't tell which repository the release belongs to. Set GITHUB_REPOSITORY (owner/name) or run this from a clone of it."; exit 1; }
SIGNER_IDENTITY=${SIGNER_IDENTITY:-https://github.com/${REPOSITORY}/.github/workflows/${RELEASE_WORKFLOW_FILE:-publish_release.yml}@refs/tags/${RELEASE_TAG}}
SUMS=${SUMS_DIR}/SHA256SUMS

fail() {
  echo "VERIFICATION FAILED: $1"
  exit 2
}

# Something outside the artifacts prevented verification. Distinct from fail() so callers don't report tampering.
environment_fail() {
  echo "COULD NOT VERIFY: $1"
  exit 3
}

for TOOL in sha256sum sigstore gh gpg; do
  command -v ${TOOL} > /dev/null || environment_fail "${TOOL} is not installed. Install it and re-run this script."
done

test -s "${SIGNING_FINGERPRINTS_FILE}" || fail "${SIGNING_FINGERPRINTS_FILE} is missing or empty. It lists the PGP keys that sign releases."
BAD_LINES=$(awk '$1 !~ /^#/ && NF && (length($1) != 40 || $1 ~ /[^0-9A-F]/)' "${SIGNING_FINGERPRINTS_FILE}")
test -z "${BAD_LINES}" || fail "${SIGNING_FINGERPRINTS_FILE} has a line that doesn't start with a 40-character upper-case fingerprint: ${BAD_LINES}"
PGP_SIGNING_FINGERPRINTS=$(awk '$1 !~ /^#/ && NF { printf "%s%s", sep, $1; sep = " " }' "${SIGNING_FINGERPRINTS_FILE}")
test -n "${PGP_SIGNING_FINGERPRINTS}" || fail "${SIGNING_FINGERPRINTS_FILE} lists no PGP keys."

test -s "${SUMS}" || fail "${SUMS} is missing or empty. Download it from the ${RELEASE_TAG} GitHub release."
test -s "${SUMS}.sigstore.json" || fail "${SUMS}.sigstore.json is missing. Download it from the ${RELEASE_TAG} GitHub release."

echo "Verifying ${SUMS} was signed by ${SIGNER_IDENTITY}"
sigstore verify identity --cert-identity "${SIGNER_IDENTITY}" --cert-oidc-issuer "${SIGNER_OIDC_ISSUER}" "${SUMS}" \
  || fail "the Sigstore signature on SHA256SUMS is invalid or wasn't created by ${SIGNER_IDENTITY}."

ARTIFACTS=()
while IFS= read -r -d '' FILE; do
  ARTIFACTS+=("${FILE}")
done < <(find "${ARTIFACT_DIR}" -type f \( -name '*.jar' -o -name '*.pom' -o -name '*.zip' \) -print0 | sort -z)

test ${#ARTIFACTS[@]} -gt 0 || fail "no .jar, .pom or .zip files found in ${ARTIFACT_DIR}."

echo "Checking ${#ARTIFACTS[@]} artifacts against SHA256SUMS"
BUNDLED=()
GNUPGHOME=$(mktemp -d)
export GNUPGHOME
trap 'rm -rf "${GNUPGHOME}"' EXIT
PGP_KEY_IMPORTED=false

FAILED_NAMES=" "
MISSING_NAMES=()

# Records a failure of one artifact, identified by file name. Stops the script unless --keep-going was given.
file_fail() {
  if [ "${KEEP_GOING}" = "true" ]; then
    echo "VERIFICATION FAILED: $2"
    case "${FAILED_NAMES}" in
      *" $1 "*) ;;
      *) FAILED_NAMES="${FAILED_NAMES}$1 " ;;
    esac
  else
    fail "$2"
  fi
}

for FILE in "${ARTIFACTS[@]}"; do
  NAME=$(basename "${FILE}")

  EXPECTED=$(awk -v name="${NAME}" '$2 == name { print $1 }' "${SUMS}")
  if [ -z "${EXPECTED}" ]; then
    file_fail "${NAME}" "${NAME} isn't listed in SHA256SUMS, so it wasn't produced by the ${RELEASE_TAG} release."
  else
    ACTUAL=$(sha256sum "${FILE}" | awk '{ print $1 }')
    test "${EXPECTED}" = "${ACTUAL}" || file_fail "${NAME}" "${NAME} has SHA-256 ${ACTUAL}, but SHA256SUMS lists ${EXPECTED}."
  fi

  if [ -f "${FILE}.sigstore.json" ]; then
    BUNDLED+=("${FILE}")
  elif [ "${COMPLETE}" = "true" ]; then
    file_fail "${NAME}" "${NAME}.sigstore.json is missing."
  fi

  if [ -f "${FILE}.asc" ]; then
    if [ "${PGP_KEY_IMPORTED}" = "false" ]; then
      for FINGERPRINT in ${PGP_SIGNING_FINGERPRINTS}; do
        gpg --batch --quiet --keyserver "${PGP_KEYSERVER}" --recv-keys "${FINGERPRINT}" \
          && PGP_KEY_IMPORTED=true \
          || echo "Warning: couldn't fetch PGP key ${FINGERPRINT} from ${PGP_KEYSERVER}."
      done
      test "${PGP_KEY_IMPORTED}" = "true" \
        || environment_fail "couldn't fetch any PGP signing key (${PGP_SIGNING_FINGERPRINTS}) from ${PGP_KEYSERVER}. Check network access to the keyserver."
    fi
    PGP_STATUS=$(gpg --batch --status-fd 1 --verify "${FILE}.asc" "${FILE}" 2> /dev/null)
    PGP_VALID=false
    for FINGERPRINT in ${PGP_SIGNING_FINGERPRINTS}; do
      if echo "${PGP_STATUS}" | grep -q "^\[GNUPG:\] VALIDSIG .* ${FINGERPRINT}$"; then
        PGP_VALID=true
      fi
    done
    test "${PGP_VALID}" = "true" \
      || file_fail "${NAME}" "${NAME}.asc isn't a valid signature from any expected PGP key (${PGP_SIGNING_FINGERPRINTS})."
  elif [ "${COMPLETE}" = "true" ]; then
    file_fail "${NAME}" "${NAME}.asc is missing."
  fi

  gh attestation verify "${FILE}" --repo "${REPOSITORY}" --cert-identity "${SIGNER_IDENTITY}" --cert-oidc-issuer "${SIGNER_OIDC_ISSUER}" > /dev/null \
    || file_fail "${NAME}" "${NAME} has no valid build provenance attestation from ${SIGNER_IDENTITY}."

done

if [ ${#BUNDLED[@]} -gt 0 ]; then
  echo "Verifying ${#BUNDLED[@]} Sigstore bundles"
  if [ "${KEEP_GOING}" = "true" ]; then
    # Verified one at a time so a bad bundle is attributed to its own file.
    for FILE in "${BUNDLED[@]}"; do
      sigstore verify identity --cert-identity "${SIGNER_IDENTITY}" --cert-oidc-issuer "${SIGNER_OIDC_ISSUER}" "${FILE}" \
        || file_fail "$(basename "${FILE}")" "the Sigstore bundle for $(basename "${FILE}") is invalid or wasn't created by ${SIGNER_IDENTITY}."
    done
  else
    sigstore verify identity --cert-identity "${SIGNER_IDENTITY}" --cert-oidc-issuer "${SIGNER_OIDC_ISSUER}" "${BUNDLED[@]}" \
      || fail "one or more Sigstore bundles are invalid or weren't created by ${SIGNER_IDENTITY}."
  fi
fi

if [ "${COMPLETE}" = "true" ]; then
  while read -r _ NAME; do
    FOUND=false
    for FILE in "${ARTIFACTS[@]}"; do
      if [ "$(basename "${FILE}")" = "${NAME}" ]; then
        FOUND=true
        break
      fi
    done
    if [ "${FOUND}" = "false" ]; then
      file_fail "${NAME}" "${NAME} is listed in SHA256SUMS but wasn't found in ${ARTIFACT_DIR}."
      MISSING_NAMES+=("${NAME}")
    fi
  done < "${SUMS}"
fi

if [ "${KEEP_GOING}" = "true" ]; then
  for NAME in "${MISSING_NAMES[@]}"; do
    echo "VERDICT ${NAME} FAIL"
  done
  for FILE in "${ARTIFACTS[@]}"; do
    NAME=$(basename "${FILE}")
    case "${FAILED_NAMES}" in
      *" ${NAME} "*) echo "VERDICT ${NAME} FAIL" ;;
      *) echo "VERDICT ${NAME} OK" ;;
    esac
  done
  FAILED_COUNT=$(echo ${FAILED_NAMES} | wc -w | tr -d ' ')
  test "${FAILED_COUNT}" -eq 0 || fail "${FAILED_COUNT} artifact(s) failed verification for ${RELEASE_TAG}."
fi

echo "Verified ${#ARTIFACTS[@]} artifacts for ${RELEASE_TAG}."
