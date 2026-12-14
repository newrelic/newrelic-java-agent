#!/bin/bash
#
# Downloads every artifact listed in a release's SHA256SUMS from Maven Central, with its Sigstore bundle and PGP
# signature, so it can be checked with verify-release-artifacts.sh.
#
# Usage: download-central-release.sh <release-tag> <sums-dir> <dest-dir>
#   release-tag  the release tag, e.g. vX.X.X
#   sums-dir     directory containing SHA256SUMS from the GitHub release
#   dest-dir     directory the artifacts are downloaded to
#
# Environment overrides:
#   MAVEN_BASE_URL         the Maven group folder, without the artifactId (defaults to the New Relic agent group)
#   ARTIFACT_NAME_PATTERN  extended regular expression; only artifacts in SHA256SUMS whose file name matches it are
#                          downloaded (e.g. '^(newrelic-agent|newrelic-java)-[0-9.]+\.(jar|zip)$'). Defaults to all.
#                          Verify the result with verify-release-artifacts.sh without --complete.

if test $# -ne 3
  then
    echo "Usage: $0 release-tag sums-dir dest-dir"
    exit 1
  fi

RELEASE_TAG=$1
SUMS=$2/SHA256SUMS
DEST_DIR=$3
VERSION=${RELEASE_TAG#v}
BASE_URL=${MAVEN_BASE_URL:-https://repo1.maven.org/maven2/com/newrelic/agent/java}

test -s "${SUMS}" || { echo "${SUMS} is missing or empty. Download it from the ${RELEASE_TAG} GitHub release."; exit 1; }
mkdir -p "${DEST_DIR}"

COUNT=0
while read -r _ NAME; do
  if [ -n "${ARTIFACT_NAME_PATTERN}" ] && ! echo "${NAME}" | grep -Eq -- "${ARTIFACT_NAME_PATTERN}"; then
    continue
  fi

  # Artifact file names are <artifactId>-<version>[-<classifier>].<extension>. Some artifacts, such as the
  # OpenTelemetry extension, publish with a "-alpha" version suffix.
  ARTIFACT_ID=${NAME%%-${VERSION}*}
  if [ "${ARTIFACT_ID}" = "${NAME}" ]; then
    echo "Can't determine the artifactId of ${NAME} for version ${VERSION}. Check that ${RELEASE_TAG} is the right release tag."
    exit 1
  fi
  ARTIFACT_VERSION=${VERSION}
  case "${NAME}" in
    "${ARTIFACT_ID}-${VERSION}-alpha"*) ARTIFACT_VERSION=${VERSION}-alpha ;;
  esac

  for FILE in "${NAME}" "${NAME}.sigstore.json" "${NAME}.asc"; do
    URL=${BASE_URL}/${ARTIFACT_ID}/${ARTIFACT_VERSION}/${FILE}
    curl -sfL --retry 3 -o "${DEST_DIR}/${FILE}" "${URL}" \
      || { echo "Failed to download ${URL}. Check that ${RELEASE_TAG} has been published to Maven Central and synced."; exit 1; }
  done
  COUNT=$((COUNT + 1))
done < "${SUMS}"

if [ "${COUNT}" -eq 0 ]; then
  echo "No artifacts in ${SUMS} match ARTIFACT_NAME_PATTERN '${ARTIFACT_NAME_PATTERN}'. Check the pattern."
  exit 1
fi

echo "Downloaded ${COUNT} artifacts for ${RELEASE_TAG} to ${DEST_DIR}."
