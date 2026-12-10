#!/bin/bash
#
# Checks the published artifacts of one release against the Sigstore-signed SHA256SUMS on its GitHub release, to detect
# tampering after publication. Covers the artifacts named in release-integrity.conf on Maven Central and, if configured,
# on an S3 download site and its CDN.
#
# Usage: check-release-integrity.sh [--full] <release-tag> <work-dir>
#   release-tag  the release tag, e.g. vX.X.X
#   work-dir     directory for downloads and results (created if needed; use a new, empty one)
#   --full       also download and hash everything (slow, about 1 GB of downloads). Without it only the cheap checks
#                run: the baseline, the S3 timing check and the Maven bundle digest check.
#
# The full check downloads the Maven files from Maven Central and verifies them with verify-release-artifacts.sh (hash,
# Sigstore bundle, PGP signature, provenance attestation). It then downloads every object in the S3 versioned folder,
# and in the current folder if this is the highest version in the bucket, from both the bucket and the CDN, and compares
# each with the signed SHA256SUMS. Files with no signature of their own that are copies of a file inside a signed zip are compared with that entry of the verified zip.
#
# The download site's index.html pages aren't in the signed SHA256SUMS and are skipped by the checks above. Instead, both
# tiers fetch the index page of the versioned folder and of the current folder from the bucket and the CDN (a page that isn't
# published yet is ignored) and record a MISMATCH if a link leads anywhere but the agent folders of the download site,
# or the page loads or runs anything (script, iframe, form, event handler, meta refresh).
#
# Writes <work-dir>/results.tsv with one tab-separated line per finding: class, channel, file, detail.
# Classes:
#   OK            a check passed
#   MISMATCH      evidence of tampering: a hash, signature, certificate claim or the release tag doesn't match
#   MISSING       something expected isn't published (yet). The caller decides how long to allow
#   ANOMALY       something unusual that couldn't be settled by hashing it: an unexpected file, a CDN copy that differs
#                 while it may still be a cached older one, or a release commit that isn't on the default branch or a
#                 protected release branch
#   NOTE          something unusual (an S3 object modified well after its release was copied) that was hashed on the
#                 bucket and the CDN and found to match the signed SHA256SUMS. Informational only
#   CHECK_FAILED  the check couldn't run (network error, tool failure). Says nothing about the artifacts
#   NO_BASELINE   a release from before signed SHA256SUMS existed, so nothing can be checked. A newer release without
#                 one is MISSING instead, because removing the baseline assets must never make a release look clean
#   GONE          the release or its tag no longer exists
#
# Also writes <work-dir>/context.env with the timestamps (epoch seconds) that grace periods are measured from:
#   published_at   when the GitHub release was published
#   maven_since    when a file of the release appeared on Maven Central (one line per file, earliest counts)
#
# Exit codes: 0 nothing but OK, NOTE or NO_BASELINE, 1 usage error, 2 at least one MISMATCH, 3 otherwise.
#
# Requires: bash, curl, jq, openssl, sigstore (pipx install sigstore), gh (authenticated), and for --full also
# unzip, gpg and sha256sum or shasum
#
# Project settings (artifact names, Maven coordinates, S3 layout, signing workflow) are read from release-integrity.conf
# next to this script, or from the file named by INTEGRITY_CONFIG. See that file for the settings it holds; the scalar
# ones can be overridden from the environment. Also:
#   GITHUB_REPOSITORY      repository the release belongs to (defaults to the repository of the current directory)
#   TIMING_WINDOW_SECONDS  how long after a folder's SHA256SUMS an S3 object may be modified (defaults to 600)
#   CDN_STALE_SECONDS      how long after a release was copied the CDN may serve an older file (defaults to 18000,
#                          the 4 hour edge cache plus an hour). A CDN difference inside this period is an ANOMALY, not
#                          a MISMATCH
#   SIGNER_IDENTITY        expected Sigstore certificate identity (defaults to RELEASE_WORKFLOW_FILE at the release tag)

SIGNER_OIDC_ISSUER=https://token.actions.githubusercontent.com
TIMING_WINDOW_SECONDS=${TIMING_WINDOW_SECONDS:-600}
CDN_STALE_SECONDS=${CDN_STALE_SECONDS:-18000}
SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)
CONFIG_FILE=${INTEGRITY_CONFIG:-${SCRIPT_DIR}/release-integrity.conf}
if [ ! -r "${CONFIG_FILE}" ]; then
  echo "Can't read the settings file ${CONFIG_FILE}. Create it from release-integrity.conf, or set INTEGRITY_CONFIG to its path."
  exit 1
fi
. "${CONFIG_FILE}"
for SETTING in FIRST_SIGNED_VERSION RELEASE_WORKFLOW_FILE EXPECTED_ENVIRONMENT MAVEN_BASE_URL; do
  if [ -z "${!SETTING}" ]; then
    echo "${SETTING} is empty in ${CONFIG_FILE}. Set it there."
    exit 1
  fi
done
if [ ${#MAVEN_FILES[@]} -eq 0 ]; then
  echo "MAVEN_FILES is empty in ${CONFIG_FILE}. List the files published to Maven Central there."
  exit 1
fi
if [ -n "${S3_BASE_URL}" ] && { [ -z "${S3_AGENT_PREFIX}" ] || [ ${#S3_REQUIRED_VERSIONED[@]} -eq 0 ]; }; then
  echo "S3_BASE_URL is set in ${CONFIG_FILE}, so S3_AGENT_PREFIX and S3_REQUIRED_VERSIONED must be set too."
  exit 1
fi
REPOSITORY=${GITHUB_REPOSITORY:-$(gh repo view --json nameWithOwner --jq .nameWithOwner 2> /dev/null)}
if [ -z "${REPOSITORY}" ]; then
  echo "Can't tell which repository to check. Set GITHUB_REPOSITORY (owner/name) or run this from a clone of it."
  exit 1
fi

FULL=false
if [ "$1" = "--full" ]; then
  FULL=true
  shift
fi

if test $# -ne 2
  then
    echo "Usage: $0 [--full] release-tag work-dir"
    exit 1
  fi

RELEASE_TAG=$1
WORK_DIR=$2
VERSION=${RELEASE_TAG#v}
SIGNER_IDENTITY=${SIGNER_IDENTITY:-https://github.com/${REPOSITORY}/.github/workflows/${RELEASE_WORKFLOW_FILE}@refs/tags/${RELEASE_TAG}}
# verify-release-artifacts.sh reads these from the environment
export SIGNER_IDENTITY MAVEN_BASE_URL GITHUB_REPOSITORY=${REPOSITORY}
SUMS_DIR=${WORK_DIR}/sums
SUMS=${SUMS_DIR}/SHA256SUMS
RESULTS=${WORK_DIR}/results.tsv
TAB=$'\t'

# Prints a setting from the settings file with the release version filled in.
expand() {
  echo "${1//@VERSION@/${VERSION}}"
}

# The artifacts checked on Maven Central: parallel lists of artifactIds and file names.
MAVEN_ARTIFACT_IDS=()
MAVEN_FILE_NAMES=()
for ENTRY in "${MAVEN_FILES[@]}"; do
  MAVEN_ARTIFACT_IDS+=("${ENTRY%%|*}")
  MAVEN_FILE_NAMES+=("$(expand "${ENTRY#*|}")")
done

S3_ENABLED=false
[ -n "${S3_BASE_URL}" ] && S3_ENABLED=true
VERSIONED_LISTING=
CURRENT_LISTING=

mkdir -p "${SUMS_DIR}"
: > "${RESULTS}"
: > "${WORK_DIR}/context.env"

# write_context <key> <epoch seconds>
write_context() {
  printf '%s=%s\n' "$1" "$2" >> "${WORK_DIR}/context.env"
}

# record <class> <channel> <file> <detail>
record() {
  printf '%s\t%s\t%s\t%s\n' "$1" "$2" "$3" "$4" >> "${RESULTS}"
  printf '%-12s %-10s %-34s %s\n' "$1" "$2" "$3" "$4"
}

finish() {
  echo
  if grep -q '^MISMATCH' "${RESULTS}"; then
    echo "Result for ${RELEASE_TAG}: MISMATCH"
    exit 2
  elif grep -qv -e '^OK' -e '^NO_BASELINE' -e '^NOTE' "${RESULTS}"; then
    echo "Result for ${RELEASE_TAG}: not clean, see findings above"
    exit 3
  fi
  echo "Result for ${RELEASE_TAG}: OK"
  exit 0
}

for TOOL in curl jq openssl sigstore gh; do
  command -v ${TOOL} > /dev/null || { record CHECK_FAILED tooling "${TOOL}" "${TOOL} is not installed. Install it and re-run."; finish; }
done

# Reads HTTP response headers on stdin and prints the Last-Modified time as epoch seconds, or nothing.
last_modified_epoch() {
  local MODIFIED
  MODIFIED=$(tr -d '\r' | awk 'tolower($1) == "last-modified:" { sub(/^[^:]*: */, ""); print }')
  [ -n "${MODIFIED}" ] || return 0
  jq -rn --arg t "${MODIFIED}" '$t | strptime("%a, %d %b %Y %H:%M:%S GMT") | mktime' 2> /dev/null
}

# retry <command...>: runs the command up to 3 times
retry() {
  local ATTEMPT
  for ATTEMPT in 1 2 3; do
    "$@" && return 0
    sleep $((ATTEMPT * 3))
  done
  return 1
}

# ---------------------------------------------------------------------------------------------------------------------
# Baseline: the signed SHA256SUMS on the GitHub release
# ---------------------------------------------------------------------------------------------------------------------

# Succeeds if version $1 is at least version $2.
version_at_least() {
  [ "$(printf '%s\n%s\n' "$2" "$1" | sort -V | head -1)" = "$2" ]
}

# Prints the value of a Fulcio certificate extension from the signing certificate in a Sigstore bundle.
certificate_claim() {
  jq -r '.verificationMaterial.certificate.rawBytes // .verificationMaterial.x509CertificateChain.certificates[0].rawBytes' "$1" \
    | base64 -d \
    | openssl x509 -inform DER -noout -text \
    | grep -A1 "^ *${2//./\\.}:" | tail -1 | sed -E 's/^[^A-Za-z0-9]*//'
}

establish_baseline() {
  local RELEASE_JSON ASSETS PUBLISHED_AT
  RELEASE_JSON=$(gh release view "${RELEASE_TAG}" --repo "${REPOSITORY}" --json assets,publishedAt 2>&1)
  if [ $? -ne 0 ]; then
    if echo "${RELEASE_JSON}" | grep -qi "release not found"; then
      record GONE github "${RELEASE_TAG}" "the release no longer exists"
      # Whether it ever reached Maven Central tells a release that vanished before publication from one deleted after.
      local SINCE
      SINCE=$(retry curl -sI --connect-timeout 30 --max-time 60 "${MAVEN_BASE_URL}/${MAVEN_ARTIFACT_IDS[0]}/${VERSION}/${MAVEN_FILE_NAMES[0]}" | last_modified_epoch)
      [ -n "${SINCE}" ] && write_context maven_since "${SINCE}"
    else
      record CHECK_FAILED github "${RELEASE_TAG}" "couldn't read the release: ${RELEASE_JSON}"
    fi
    return 1
  fi
  ASSETS=$(echo "${RELEASE_JSON}" | jq -r '.assets[].name')
  PUBLISHED_AT=$(echo "${RELEASE_JSON}" | jq -r '.publishedAt // empty | fromdateiso8601')
  [ -n "${PUBLISHED_AT}" ] && write_context published_at "${PUBLISHED_AT}"
  if ! echo "${ASSETS}" | grep -qx "SHA256SUMS" || ! echo "${ASSETS}" | grep -qx "SHA256SUMS.sigstore.json"; then
    if version_at_least "${VERSION}" "${FIRST_SIGNED_VERSION}"; then
      # Either the release workflow hasn't finished attaching the files, or someone removed them.
      record MISSING github SHA256SUMS "${RELEASE_TAG} should have a signed SHA256SUMS (releases from ${FIRST_SIGNED_VERSION} do) but its assets aren't there"
    else
      record NO_BASELINE github "${RELEASE_TAG}" "the release predates the signed SHA256SUMS (${FIRST_SIGNED_VERSION})"
    fi
    return 1
  fi

  retry gh release download "${RELEASE_TAG}" --repo "${REPOSITORY}" --dir "${SUMS_DIR}" --clobber \
      --pattern SHA256SUMS --pattern SHA256SUMS.sigstore.json > /dev/null 2>&1 \
    || { record CHECK_FAILED github SHA256SUMS "couldn't download SHA256SUMS from the release"; return 1; }

  local OUTPUT
  OUTPUT=$(retry sigstore verify identity --cert-identity "${SIGNER_IDENTITY}" --cert-oidc-issuer "${SIGNER_OIDC_ISSUER}" "${SUMS}" 2>&1)
  if [ $? -ne 0 ]; then
    # sigstore prints "FAIL: <file>" when verification itself failed. Anything else means it couldn't run.
    if echo "${OUTPUT}" | grep -q "FAIL:"; then
      record MISMATCH github SHA256SUMS "signature invalid or not created by ${SIGNER_IDENTITY}"
    else
      record CHECK_FAILED github SHA256SUMS "sigstore couldn't run: $(echo "${OUTPUT}" | tail -1)"
    fi
    return 1
  fi
  record OK github SHA256SUMS "signed by ${SIGNER_IDENTITY}"

  local ENVIRONMENT CERT_COMMIT TAG_COMMIT STATUS
  ENVIRONMENT=$(certificate_claim "${SUMS}.sigstore.json" 1.3.6.1.4.1.57264.1.23)
  if [ -z "${ENVIRONMENT}" ]; then
    # The signature was already verified, so a certificate we can't read is a problem with this tool, not tampering.
    record CHECK_FAILED github environment "couldn't read the environment claim from the signing certificate (openssl: $(openssl version))"
  elif [ "${ENVIRONMENT}" = "${EXPECTED_ENVIRONMENT}" ]; then
    record OK github environment "${ENVIRONMENT}"
  else
    record MISMATCH github environment "certificate says '${ENVIRONMENT}', expected '${EXPECTED_ENVIRONMENT}'"
  fi

  CERT_COMMIT=$(certificate_claim "${SUMS}.sigstore.json" 1.3.6.1.4.1.57264.1.3)
  if ! echo "${CERT_COMMIT}" | grep -Eq '^[0-9a-f]{40}$'; then
    record CHECK_FAILED github commit "couldn't read the commit claim from the signing certificate: '${CERT_COMMIT}' (openssl: $(openssl version))"
    return 0
  fi

  # The tag must still point at the commit the release workflow ran from.
  TAG_COMMIT=$(retry gh api "repos/${REPOSITORY}/commits/${RELEASE_TAG}" --jq .sha 2> /dev/null)
  if [ -z "${TAG_COMMIT}" ]; then
    if gh api "repos/${REPOSITORY}/git/ref/tags/${RELEASE_TAG}" 2>&1 | grep -q "HTTP 404"; then
      record GONE github tag "${RELEASE_TAG} no longer exists, but the release was built from ${CERT_COMMIT:0:12}"
    else
      record CHECK_FAILED github tag "couldn't resolve ${RELEASE_TAG} to a commit"
    fi
  elif [ "${TAG_COMMIT}" = "${CERT_COMMIT}" ]; then
    record OK github tag "${RELEASE_TAG} still points at ${CERT_COMMIT:0:12}"
  else
    record MISMATCH github tag "${RELEASE_TAG} points at ${TAG_COMMIT:0:12}, but the release was built from ${CERT_COMMIT:0:12}"
  fi

  check_release_commit_branch "${CERT_COMMIT}"
  return 0
}

# The commit the release was built from should be in the default branch, or in a protected release branch (a point
# release with cherry-picked commits).
check_release_commit_branch() {
  local COMMIT=$1 DEFAULT_BRANCH STATUS RELEASE_BRANCH FOUND
  DEFAULT_BRANCH=$(retry gh api "repos/${REPOSITORY}" --jq .default_branch 2> /dev/null)
  if [ -z "${DEFAULT_BRANCH}" ]; then
    record CHECK_FAILED github commit "couldn't read the default branch of ${REPOSITORY}"
    return
  fi
  STATUS=$(retry gh api "repos/${REPOSITORY}/compare/${DEFAULT_BRANCH}...${COMMIT}" --jq .status 2> /dev/null)
  case "${STATUS}" in
    identical|behind) record OK github commit "${COMMIT:0:12} is on ${DEFAULT_BRANCH}"; return ;;
    "") record CHECK_FAILED github commit "couldn't compare ${COMMIT:0:12} with ${DEFAULT_BRANCH}"; return ;;
  esac

  RELEASE_BRANCH=$(find_release_branch "${COMMIT}")
  FOUND=$?
  case ${FOUND} in
    0) record OK github commit "${COMMIT:0:12} isn't on ${DEFAULT_BRANCH}, but is on the protected release branch ${RELEASE_BRANCH}" ;;
    2) record CHECK_FAILED github commit "${COMMIT:0:12} isn't on ${DEFAULT_BRANCH}, and the release branches couldn't be read" ;;
    # The signed certificate, the environment claim and the tag check carry the weight, so this is a warning.
    *)
      if [ ${#RELEASE_BRANCH_PATTERNS[@]} -gt 0 ]; then
        record ANOMALY github commit "${COMMIT:0:12} isn't on ${DEFAULT_BRANCH} (status: ${STATUS}) or on a protected branch matching RELEASE_BRANCH_PATTERNS. Expected only for a release built from an unprotected branch"
      else
        record ANOMALY github commit "${COMMIT:0:12} isn't on ${DEFAULT_BRANCH} (status: ${STATUS}), and RELEASE_BRANCH_PATTERNS is empty. Expected for a release built from another branch"
      fi ;;
  esac
}

# Prints the first protected branch matching RELEASE_BRANCH_PATTERNS whose history contains the commit $1. Returns 0 if
# there is one, 1 if there isn't, 2 if GitHub couldn't be read.
find_release_branch() {
  local BRANCHES BRANCH PATTERN STATUS
  [ ${#RELEASE_BRANCH_PATTERNS[@]} -gt 0 ] || return 1
  BRANCHES=$(retry gh api --paginate "repos/${REPOSITORY}/branches?protected=true&per_page=100" --jq '.[].name' 2> /dev/null) || return 2
  while read -r BRANCH; do
    [ -n "${BRANCH}" ] || continue
    for PATTERN in "${RELEASE_BRANCH_PATTERNS[@]}"; do
      [[ "${BRANCH}" =~ ${PATTERN} ]] || continue
      STATUS=$(retry gh api "repos/${REPOSITORY}/compare/${BRANCH}...$1" --jq .status 2> /dev/null) || return 2
      case "${STATUS}" in
        identical|behind) echo "${BRANCH}"; return 0 ;;
      esac
      break
    done
  done <<< "${BRANCHES}"
  return 1
}

# Prints the SHA-256 that the signed SHA256SUMS lists for a file name.
expected_hash() {
  awk -v name="$1" '$2 == name { print $1 }' "${SUMS}"
}

# ---------------------------------------------------------------------------------------------------------------------
# Fast tier, S3: every object in a folder must have been written at about the same time as the folder's SHA256SUMS
# ---------------------------------------------------------------------------------------------------------------------

# Prints "<file name> <size> <last modified epoch seconds>" (tab separated) for each object directly in a folder of the
# agent prefix, except *.html: the index pages are regenerated by the download site whenever anything changes, and the
# signed SHA256SUMS has no entry for them. Returns non-zero if the listing couldn't be read.
list_s3_folder() {
  local FOLDER=$1 XML
  XML=$(retry curl -sf "${S3_BASE_URL}/?prefix=${S3_AGENT_PREFIX}/${FOLDER}/&delimiter=/") || return 1
  echo "${XML}" | grep -q "<IsTruncated>true</IsTruncated>" && return 1
  echo "${XML}" \
    | sed 's/<Contents>/\
/g' \
    | grep '^<Key>' \
    | sed -E "s|<Key>[^<]*/([^</]*)</Key><LastModified>([^<]*)</LastModified>.*<Size>([0-9]+)</Size>.*|\\1${TAB}\\3${TAB}\\2|" \
    | grep -v "\\.html${TAB}" \
    | jq -Rr 'split("\t") | [.[0], .[1], (.[2] | sub("\\.[0-9]+Z$"; "Z") | fromdateiso8601 | tostring)] | @tsv'
}

# Prints the epoch time a folder was copied: its own SHA256SUMS' modification time, or for folders without one (releases
# before 9.6.0) the oldest object's.
folder_anchor() {
  local ANCHOR
  ANCHOR=$(echo "$1" | awk -F'\t' '$1 == "SHA256SUMS" { print $3 }')
  [ -n "${ANCHOR}" ] || ANCHOR=$(echo "$1" | cut -f3 | sort -n | head -1)
  echo "${ANCHOR}"
}

# An object modified well after its folder was copied is only a signal. Hash it on the bucket and the CDN: a match is a
# NOTE (informational), a mismatch is recorded as a MISMATCH, and an object that can't be hashed stays an ANOMALY.
# check_late_object <folder> <name> <delta text> <folder copied at (epoch)>
check_late_object() {
  local FOLDER=$1 NAME=$2 DELTA=$3 COPIED=$4 EXPECTED MATCHES=true
  local WHAT="modified later than the folder's SHA256SUMS ${DELTA}, window is ${TIMING_WINDOW_SECONDS}s"

  if [ "${FOLDER}" != "${VERSION}" ]; then
    # current/ may hold another release's files, so this release's signed list can't judge them. The full check does.
    record ANOMALY s3 "${FOLDER}/${NAME}" "${WHAT}. Not hashed: ${FOLDER}/ may hold another release"
    return
  fi
  ensure_extracted_hash "${NAME}"
  EXPECTED=$(expected_for_name "${NAME}")
  if [ -z "${EXPECTED}" ]; then
    record ANOMALY s3 "${FOLDER}/${NAME}" "${WHAT}. Not hashed: the signed list has nothing to compare it with"
    return
  fi
  check_download s3 "${S3_BASE_URL}" "${FOLDER}" "${NAME}" "${EXPECTED}" "${COPIED}" || MATCHES=false
  if [ -n "${CDN_BASE_URL}" ]; then
    check_download cdn "${CDN_BASE_URL}" "${FOLDER}" "${NAME}" "${EXPECTED}" "${COPIED}" || MATCHES=false
  fi
  if [ "${MATCHES}" = "true" ]; then
    record NOTE s3 "${FOLDER}/${NAME}" "${WHAT}, but its content matches the signed SHA256SUMS${CDN_BASE_URL:+ on the bucket and the CDN}"
  fi
}

# check_s3_timing <folder> <label> <required file>...
# Leaves the folder's listing in S3_LISTING for the caller.
check_s3_timing() {
  local FOLDER=$1 LABEL=$2
  shift 2
  S3_LISTING=$(list_s3_folder "${FOLDER}")
  if [ $? -ne 0 ]; then
    record CHECK_FAILED s3 "${LABEL}" "couldn't read the bucket listing for ${FOLDER}/"
    S3_LISTING=
    return
  fi
  if [ -z "${S3_LISTING}" ]; then
    record MISSING s3 "${LABEL}" "no objects in ${FOLDER}/"
    return
  fi

  local REQUIRED
  for REQUIRED in "$@"; do
    echo "${S3_LISTING}" | cut -f1 | grep -qx "${REQUIRED}" \
      || record MISSING s3 "${FOLDER}/${REQUIRED}" "not in the bucket"
  done

  local ANCHOR
  ANCHOR=$(folder_anchor "${S3_LISTING}")

  local LATE NAME DELTA
  LATE=$(echo "${S3_LISTING}" | awk -F'\t' -v anchor="${ANCHOR}" -v window="${TIMING_WINDOW_SECONDS}" \
    '$3 - anchor > window { printf "%s (+%ds)\n", $1, $3 - anchor }')
  if [ -n "${LATE}" ]; then
    while read -r NAME DELTA; do
      check_late_object "${FOLDER}" "${NAME}" "${DELTA}" "${ANCHOR}"
    done <<< "${LATE}"
  else
    record OK s3 "${LABEL}" "all $(echo "${S3_LISTING}" | wc -l | tr -d ' ') objects within ${TIMING_WINDOW_SECONDS}s of the folder's SHA256SUMS"
  fi
}

# The download site's index.html pages are regenerated whenever anything in the folder changes and the signed
# SHA256SUMS has no entry for them, so they can't be hashed. What matters is where they lead visitors, so check that
# every link goes to the folders of the download site (a path on the same host, or the CDN host) and that the page
# loads or runs nothing else. A page that isn't published is skipped.
# check_index_page <folder>
check_index_page() {
  local FOLDER=$1 CHANNEL BASE URL STATUS CURL_STATUS VALUE LINKS BAD_COUNT BAD ACTIVE
  local FILE=${WORK_DIR}/index.tmp
  for CHANNEL in s3 ${CDN_BASE_URL:+cdn}; do
    if [ "${CHANNEL}" = s3 ]; then BASE=${S3_BASE_URL}; else BASE=${CDN_BASE_URL}; fi
    URL=${BASE}/${S3_AGENT_PREFIX}/${FOLDER}/index.html
    rm -f "${FILE}"
    STATUS=$(curl -s -o "${FILE}" -w '%{http_code}' --retry 3 --connect-timeout 30 --max-time 60 --max-filesize 1000000 "${URL}" < /dev/null)
    CURL_STATUS=$?
    if [ ${CURL_STATUS} -ne 0 ]; then
      record CHECK_FAILED "${CHANNEL}" "${FOLDER}/index.html" "download failed (curl exit ${CURL_STATUS}) from ${URL}"
      rm -f "${FILE}"
      continue
    fi
    case "${STATUS}" in
      200) ;;
      404) rm -f "${FILE}"; continue ;;
      *) record CHECK_FAILED "${CHANNEL}" "${FOLDER}/index.html" "HTTP ${STATUS} from ${URL}"; rm -f "${FILE}"; continue ;;
    esac

    LINKS=0
    BAD_COUNT=0
    BAD=
    while IFS= read -r VALUE; do
      LINKS=$((LINKS + 1))
      case "${VALUE}" in
        *\\*|*\&*|*[[:cntrl:]]*) ;;
        "/${S3_AGENT_PREFIX}"|"/${S3_AGENT_PREFIX}/"*|"${CDN_BASE_URL}/${S3_AGENT_PREFIX}"|"${CDN_BASE_URL}/${S3_AGENT_PREFIX}/"*) continue ;;
      esac
      BAD_COUNT=$((BAD_COUNT + 1))
      if [ ${BAD_COUNT} -le 3 ]; then
        BAD="${BAD}${BAD:+, }'$(echo "${VALUE}" | tr -cd '[:print:]' | cut -c1-100)'"
      fi
    done < <(grep -ioE "(href|src|action|formaction|data|poster|srcset)[[:space:]]*=[[:space:]]*(\"[^\"]*\"|'[^']*'|[^[:space:]>\"']+)" "${FILE}" \
      | sed -E "s/^[^=]*=[[:space:]]*//; s/^[\"']//; s/[\"']\$//")

    ACTIVE=$(grep -ioE "<[[:space:]]*(script|iframe|frame|object|embed|form|base|link)[^>]*>?|<[[:space:]]*meta[^>]*http-equiv[^>]*>?|[[:space:]]on[a-z]+[[:space:]]*=|javascript:" "${FILE}" \
      | head -3 | tr '\n' ' ' | tr -cd '[:print:]' | cut -c1-150)
    rm -f "${FILE}"

    if [ ${BAD_COUNT} -eq 0 ] && [ -z "${ACTIVE}" ]; then
      record OK "${CHANNEL}" "${FOLDER}/index.html" "${LINKS} links, all within ${S3_AGENT_PREFIX}/ on the download site"
    else
      [ ${BAD_COUNT} -gt 0 ] && BAD="${BAD_COUNT} link(s) lead away from the download site: ${BAD}. "
      [ -n "${ACTIVE}" ] && ACTIVE="the page loads or runs something: ${ACTIVE}. "
      record MISMATCH "${CHANNEL}" "${FOLDER}/index.html" "${BAD}${ACTIVE}This page isn't covered by the signed SHA256SUMS"
    fi
  done
}

# ---------------------------------------------------------------------------------------------------------------------
# Fast tier, Maven Central: the small Sigstore bundle's signed digest must equal the signed SHA256SUMS entry
# ---------------------------------------------------------------------------------------------------------------------

# check_maven_bundle <artifact id> <file name>
check_maven_bundle() {
  local URL=${MAVEN_BASE_URL}/$1/${VERSION}/$2 EXPECTED STATUS HEADERS BUNDLE SIGNED SIZE S3_SIZE SINCE
  EXPECTED=$(expected_hash "$2")
  if [ -z "${EXPECTED}" ]; then
    record MISMATCH maven "$2" "isn't listed in the signed SHA256SUMS"
    return
  fi

  HEADERS=$(retry curl -sI --connect-timeout 30 --max-time 60 "${URL}" | tr -d '\r')
  STATUS=$(echo "${HEADERS}" | awk 'NR == 1 { print $2 }')
  case "${STATUS}" in
    200) ;;
    404) record MISSING maven "$2" "not on Maven Central yet"; return ;;
    *) record CHECK_FAILED maven "$2" "HEAD returned HTTP ${STATUS:-none}"; return ;;
  esac

  BUNDLE=${WORK_DIR}/maven-$2.sigstore.json
  retry curl -sf -o "${BUNDLE}" "${URL}.sigstore.json" \
    || { record MISSING maven "$2.sigstore.json" "couldn't download the Sigstore bundle"; return; }
  SIGNED=$(jq -r '.messageSignature.messageDigest.digest // empty' "${BUNDLE}" | base64 -d | od -An -v -tx1 | tr -d ' \n')
  if [ -z "${SIGNED}" ]; then
    record CHECK_FAILED maven "$2" "the Sigstore bundle has no message digest"
  elif [ "${SIGNED}" = "${EXPECTED}" ]; then
    record OK maven "$2" "bundle digest equals the signed SHA256SUMS entry (the bundle isn't signature-checked in this tier)"
  else
    record MISMATCH maven "$2" "bundle digest ${SIGNED:0:16}… differs from the signed ${EXPECTED:0:16}…"
  fi

  # Size must also agree with the S3 copy, a cheap cross-channel consistency check.
  SIZE=$(echo "${HEADERS}" | awk 'tolower($1) == "content-length:" { print $2 }')
  # When the file appeared on Maven Central, for the S3 grace period (the S3 copy can only start after that).
  SINCE=$(echo "${HEADERS}" | last_modified_epoch)
  [ -n "${SINCE}" ] && write_context maven_since "${SINCE}"
  S3_SIZE=$(echo "${VERSIONED_LISTING}" | awk -F'\t' -v name="$2" '$1 == name { print $2 }')
  if [ -z "${SIZE}" ]; then
    record CHECK_FAILED maven "$2" "Maven Central didn't report a Content-Length, so the size couldn't be compared with S3"
  elif [ -z "${S3_SIZE}" ]; then
    : # Not on S3 (yet). Already reported as MISSING by the S3 check.
  elif [ "${SIZE}" = "${S3_SIZE}" ]; then
    record OK maven "$2" "size ${SIZE} equals the S3 copy"
  else
    record MISMATCH maven "$2" "size ${SIZE} differs from the S3 copy (${S3_SIZE})"
  fi
}

# ---------------------------------------------------------------------------------------------------------------------
# Full tier
# ---------------------------------------------------------------------------------------------------------------------

sha256_of() {
  if command -v sha256sum > /dev/null; then
    sha256sum "$1" | awk '{ print $1 }'
  else
    shasum -a 256 "$1" | awk '{ print $1 }'
  fi
}

# Hashes of the ARCHIVE_ENTRIES (unsigned files that are copies of a file inside a signed zip), one file per published name in
# ${WORK_DIR}/extracted. A name has no file until the Maven zip it comes from has been verified.
extracted_hash() {
  cat "${WORK_DIR}/extracted/$1" 2> /dev/null
}

# extract_entry_hash <archive entry> <zip path> <record|quiet>
# Stores the hash of the entry's file inside the zip. Fails if the file can't be read from it.
extract_entry_hash() {
  local NAME ZIP_NAME ENTRY_PATH HASH
  IFS='|' read -r NAME ZIP_NAME ENTRY_PATH <<< "$1"
  mkdir -p "${WORK_DIR}/extracted"
  if unzip -p "$2" "${ENTRY_PATH}" > "${WORK_DIR}/extracted/${NAME}.tmp" 2> /dev/null; then
    HASH=$(sha256_of "${WORK_DIR}/extracted/${NAME}.tmp")
    rm -f "${WORK_DIR}/extracted/${NAME}.tmp"
    echo "${HASH}" > "${WORK_DIR}/extracted/${NAME}"
    return 0
  fi
  rm -f "${WORK_DIR}/extracted/${NAME}.tmp"
  [ "$3" = record ] && record CHECK_FAILED maven "${NAME}" "couldn't read ${ENTRY_PATH} from the verified zip"
  return 1
}

# Prints the artifactId of a file in MAVEN_FILES.
maven_artifact_id_of() {
  local INDEX
  for INDEX in "${!MAVEN_FILE_NAMES[@]}"; do
    if [ "${MAVEN_FILE_NAMES[${INDEX}]}" = "$1" ]; then
      echo "${MAVEN_ARTIFACT_IDS[${INDEX}]}"
      return
    fi
  done
}

# If $1 is a published name from ARCHIVE_ENTRIES, stores its hash, taken from the zip on Maven Central after checking
# that zip against the signed list. Tried once per zip. The full tier stores them from the fully verified zip instead.
ensure_extracted_hash() {
  local ENTRY NAME ZIP_NAME ENTRY_ZIP ZIP ARTIFACT_ID
  for ENTRY in "${ARCHIVE_ENTRIES[@]}"; do
    IFS='|' read -r NAME ZIP_NAME _ <<< "${ENTRY}"
    [ "${NAME}" = "$1" ] || continue
    ZIP_NAME=$(expand "${ZIP_NAME}")
    ZIP=${WORK_DIR}/extracted-source.zip
    mkdir -p "${WORK_DIR}/extracted"
    if [ -s "${WORK_DIR}/extracted/${NAME}" ] || [ -e "${WORK_DIR}/extracted/.tried-${ZIP_NAME}" ]; then
      return 0
    fi
    : > "${WORK_DIR}/extracted/.tried-${ZIP_NAME}"
    command -v unzip > /dev/null || return 0
    ARTIFACT_ID=$(maven_artifact_id_of "${ZIP_NAME}")
    [ -n "${ARTIFACT_ID}" ] || return 0
    retry curl -sf --connect-timeout 30 --max-time 900 -o "${ZIP}" "${MAVEN_BASE_URL}/${ARTIFACT_ID}/${VERSION}/${ZIP_NAME}" || return 0
    if [ "$(sha256_of "${ZIP}")" != "$(expected_hash "${ZIP_NAME}")" ]; then
      record MISMATCH maven "${ZIP_NAME}" "the zip downloaded from Maven Central differs from the signed SHA256SUMS"
    else
      for ENTRY in "${ARCHIVE_ENTRIES[@]}"; do
        IFS='|' read -r NAME ENTRY_ZIP _ <<< "${ENTRY}"
        [ "$(expand "${ENTRY_ZIP}")" = "${ZIP_NAME}" ] && extract_entry_hash "${ENTRY}" "${ZIP}" quiet
      done
    fi
    rm -f "${ZIP}"
    return 0
  done
}

# Downloads the MAVEN_FILES from Maven Central and verifies them completely with verify-release-artifacts.sh.
check_maven_full() {
  local DIR=${WORK_DIR}/maven LOG=${WORK_DIR}/maven-download.log VERIFY_LOG=${WORK_DIR}/maven-verify.log STATUS ATTEMPT NAME VERDICT
  local FAILURE ENTRY ZIP_NAME NAME_PATTERN=

  for NAME in "${MAVEN_FILE_NAMES[@]}"; do
    NAME_PATTERN="${NAME_PATTERN}${NAME_PATTERN:+|}${NAME//./\\.}"
  done

  ARTIFACT_NAME_PATTERN="^(${NAME_PATTERN})\$" \
    "${SCRIPT_DIR}/download-central-release.sh" "${RELEASE_TAG}" "${SUMS_DIR}" "${DIR}" > "${LOG}" 2>&1 \
    || { record CHECK_FAILED maven download "couldn't download the artifacts from Maven Central: $(tail -1 "${LOG}")"; return; }

  # gh reports a network error the same way as an invalid attestation (exit 2), so a failure is retried once. Each
  # attempt gets its own log, so only the last attempt's verdicts count.
  for ATTEMPT in 1 2; do
    "${SCRIPT_DIR}/verify-release-artifacts.sh" --keep-going "${RELEASE_TAG}" "${SUMS_DIR}" "${DIR}" > "${VERIFY_LOG}" 2>&1
    STATUS=$?
    [ ${STATUS} -ne 2 ] && break
    sleep 10
  done

  if [ ${STATUS} -ne 0 ] && [ ${STATUS} -ne 2 ]; then
    record CHECK_FAILED maven verification "couldn't verify (exit ${STATUS}): $(tail -1 "${VERIFY_LOG}")"
    return
  fi

  FAILURE=$(grep -m1 "VERIFICATION FAILED" "${VERIFY_LOG}" | sed 's/^VERIFICATION FAILED: //')
  grep '^VERDICT ' "${VERIFY_LOG}" | while read -r _ NAME VERDICT; do
    if [ "${VERDICT}" = "OK" ]; then
      record OK maven "${NAME}" "hash, Sigstore bundle, PGP signature and attestation verified"
    else
      record MISMATCH maven "${NAME}" "failed verification: ${FAILURE}"
    fi
  done
  if [ ${STATUS} -eq 2 ] && ! grep -q '^VERDICT .* FAIL' "${VERIFY_LOG}"; then
    record MISMATCH maven verification "verification failed before any artifact was checked: ${FAILURE}"
  fi
  # Nothing may go unreported: every artifact must have received a verdict.
  for NAME in "${MAVEN_FILE_NAMES[@]}"; do
    grep -q "^VERDICT ${NAME//./\\.} " "${VERIFY_LOG}" \
      || record CHECK_FAILED maven "${NAME}" "verification gave no verdict for this file (see ${VERIFY_LOG})"
  done

  # Files that are published on their own have no signature, so the verified zip they were copied from is their anchor.
  for ENTRY in "${ARCHIVE_ENTRIES[@]}"; do
    IFS='|' read -r _ ZIP_NAME _ <<< "${ENTRY}"
    ZIP_NAME=$(expand "${ZIP_NAME}")
    if grep -q "^VERDICT ${ZIP_NAME//./\\.} OK" "${VERIFY_LOG}"; then
      extract_entry_hash "${ENTRY}" "${DIR}/${ZIP_NAME}" record
    fi
  done
}

# Prints the highest version folder in the bucket that has a GitHub release. The bucket listing isn't trusted on its
# own: a folder someone adds to the bucket without a release (say 99.0.0) mustn't decide that current/ goes unchecked.
highest_s3_version() {
  local XML TAGS VERSION_FOLDER
  XML=$(retry curl -sf "${S3_BASE_URL}/?prefix=${S3_AGENT_PREFIX}/&delimiter=/") || return 1
  echo "${XML}" | grep -q "<IsTruncated>true</IsTruncated>" && return 1
  TAGS=$(retry gh release list --repo "${REPOSITORY}" --limit 1000 --json tagName --jq '.[].tagName') || return 1
  echo "${XML}" \
    | grep -o "<Prefix>${S3_AGENT_PREFIX}/[0-9][^<]*/</Prefix>" \
    | sed -E 's|.*/([^/]+)/</Prefix>|\1|' \
    | while read -r VERSION_FOLDER; do
        echo "${TAGS}" | grep -qx "v${VERSION_FOLDER}" && echo "${VERSION_FOLDER}"
      done \
    | sort -V | tail -1
}

# Prints the hash the signed baseline gives a file name in the S3 folders, or nothing if the name isn't expected.
expected_for_name() {
  local ENTRY
  for ENTRY in "${S3_FILES[@]}"; do
    if [ "$(expand "${ENTRY%%=*}")" = "$1" ]; then
      expected_hash "$(expand "${ENTRY#*=}")"
      return
    fi
  done
  for ENTRY in "${ARCHIVE_ENTRIES[@]}"; do
    if [ "${ENTRY%%|*}" = "$1" ]; then
      extracted_hash "$1"
      return
    fi
  done
  case "$1" in
    SHA256SUMS) sha256_of "${SUMS}" ;;
    SHA256SUMS.sigstore.json) sha256_of "${SUMS}.sigstore.json" ;;
  esac
}

# check_download <channel> <base url> <folder> <name> <expected hash> <folder copied at (epoch)>
# Succeeds only if the download matched the expected hash. Every outcome is also recorded.
check_download() {
  local CHANNEL=$1 URL=$2/${S3_AGENT_PREFIX}/$3/$4 FOLDER=$3 NAME=$4 EXPECTED=$5 COPIED=$6
  local FILE=${WORK_DIR}/download.tmp STATUS CURL_STATUS ACTUAL AGE DETAIL
  rm -f "${FILE}"
  STATUS=$(curl -s -o "${FILE}" -w '%{http_code}' --retry 3 --connect-timeout 30 --max-time 900 "${URL}" < /dev/null)
  CURL_STATUS=$?
  if [ ${CURL_STATUS} -ne 0 ]; then
    # A transfer that broke off mid-body still reports the HTTP status of its headers, so it can't be hashed.
    record CHECK_FAILED "${CHANNEL}" "${FOLDER}/${NAME}" "download failed (curl exit ${CURL_STATUS}) from ${URL}"
    rm -f "${FILE}"
    return 1
  fi
  case "${STATUS}" in
    200) ;;
    404) record MISSING "${CHANNEL}" "${FOLDER}/${NAME}" "HTTP 404 from ${URL}"; rm -f "${FILE}"; return 1 ;;
    *) record CHECK_FAILED "${CHANNEL}" "${FOLDER}/${NAME}" "HTTP ${STATUS} from ${URL}"; rm -f "${FILE}"; return 1 ;;
  esac
  ACTUAL=$(sha256_of "${FILE}")
  case "${NAME}" in
    *.jar|*.zip) [ "$(head -c 2 "${FILE}")" = "PK" ] || DETAIL=" (the response isn't a zip file)" ;;
  esac
  rm -f "${FILE}"

  if [ "${ACTUAL}" = "${EXPECTED}" ]; then
    record OK "${CHANNEL}" "${FOLDER}/${NAME}" "matches the signed SHA256SUMS"
    return 0
  fi
  DETAIL="has SHA-256 ${ACTUAL:0:16}…, expected ${EXPECTED:0:16}…${DETAIL}"
  AGE=$(( $(date +%s) - COPIED ))
  if [ "${CHANNEL}" = cdn ] && [ ${AGE} -lt ${CDN_STALE_SECONDS} ]; then
    record ANOMALY cdn "${FOLDER}/${NAME}" "${DETAIL}. The folder was copied ${AGE}s ago, so this may be a stale CDN cache"
  else
    record MISMATCH "${CHANNEL}" "${FOLDER}/${NAME}" "${DETAIL}"
  fi
  return 1
}

# check_s3_content <folder> <listing>: hashes every object in the folder, through the bucket and, if there is one, through the CDN
check_s3_content() {
  local FOLDER=$1 LISTING=$2 COPIED NAME EXPECTED
  COPIED=$(folder_anchor "${LISTING}")
  while IFS=$'\t' read -r NAME _; do
    [ -n "${NAME}" ] || continue
    EXPECTED=$(expected_for_name "${NAME}")
    if [ -z "${EXPECTED}" ]; then
      if is_archive_entry "${NAME}"; then
        record CHECK_FAILED s3 "${FOLDER}/${NAME}" "no verified zip to compare ${NAME} with"
      else
        record ANOMALY s3 "${FOLDER}/${NAME}" "isn't a file this release is expected to publish here"
      fi
      continue
    fi
    check_download s3 "${S3_BASE_URL}" "${FOLDER}" "${NAME}" "${EXPECTED}" "${COPIED}"
    if [ -n "${CDN_BASE_URL}" ]; then
      check_download cdn "${CDN_BASE_URL}" "${FOLDER}" "${NAME}" "${EXPECTED}" "${COPIED}"
    fi
  done <<< "${LISTING}"
}

# Succeeds if $1 is a published name from ARCHIVE_ENTRIES.
is_archive_entry() {
  local ENTRY
  for ENTRY in "${ARCHIVE_ENTRIES[@]}"; do
    [ "${ENTRY%%|*}" = "$1" ] && return 0
  done
  return 1
}

full_checks() {
  local HIGHEST
  for TOOL in unzip gpg; do
    command -v ${TOOL} > /dev/null || { record CHECK_FAILED tooling "${TOOL}" "${TOOL} is not installed. Install it and re-run."; return; }
  done
  command -v sha256sum > /dev/null || command -v shasum > /dev/null \
    || { record CHECK_FAILED tooling sha256sum "neither sha256sum nor shasum is installed."; return; }

  check_maven_full

  [ "${S3_ENABLED}" = true ] || return

  if [ -n "${VERSIONED_LISTING}" ]; then
    check_s3_content "${VERSION}" "${VERSIONED_LISTING}"
  fi

  # The current folder holds the highest version's files. A point release on an older line leaves it alone.
  [ -n "${S3_CURRENT_FOLDER}" ] || return
  HIGHEST=$(highest_s3_version)
  if [ -z "${HIGHEST}" ]; then
    record CHECK_FAILED s3 "${S3_CURRENT_FOLDER}" "couldn't find the highest released version in the bucket"
  elif [ "${HIGHEST}" != "${VERSION}" ]; then
    record OK s3 "${S3_CURRENT_FOLDER}" "not compared: ${S3_CURRENT_FOLDER}/ holds ${HIGHEST}, the highest released version in the bucket"
  elif [ -n "${CURRENT_LISTING}" ]; then
    check_s3_content "${S3_CURRENT_FOLDER}" "${CURRENT_LISTING}"
  fi
}

# ---------------------------------------------------------------------------------------------------------------------

echo "Checking ${RELEASE_TAG} (work dir ${WORK_DIR})"
echo

establish_baseline || finish

if [ "${S3_ENABLED}" = true ]; then
  REQUIRED_FILES=()
  for ENTRY in "${S3_REQUIRED_VERSIONED[@]}"; do REQUIRED_FILES+=("$(expand "${ENTRY}")"); done
  check_s3_timing "${VERSION}" "versioned folder" "${REQUIRED_FILES[@]}"
  VERSIONED_LISTING=${S3_LISTING}

  if [ -n "${S3_CURRENT_FOLDER}" ]; then
    REQUIRED_FILES=()
    for ENTRY in "${S3_REQUIRED_CURRENT[@]}"; do REQUIRED_FILES+=("$(expand "${ENTRY}")"); done
    check_s3_timing "${S3_CURRENT_FOLDER}" "current folder" "${REQUIRED_FILES[@]}"
    CURRENT_LISTING=${S3_LISTING}
  fi

  check_index_page "${VERSION}"
  [ -n "${S3_CURRENT_FOLDER}" ] && check_index_page "${S3_CURRENT_FOLDER}"
fi

for INDEX in "${!MAVEN_FILE_NAMES[@]}"; do
  check_maven_bundle "${MAVEN_ARTIFACT_IDS[${INDEX}]}" "${MAVEN_FILE_NAMES[${INDEX}]}"
done

if [ "${FULL}" = "true" ]; then
  full_checks
fi

finish
