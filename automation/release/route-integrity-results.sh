#!/bin/bash
#
# Decides which findings of check-release-integrity.sh need an alert, and where it goes, by applying grace periods.
#
# Usage: route-integrity-results.sh [--now <epoch seconds>] <release-tag> <check-work-dir> <out-dir>
#   release-tag      the release the results are for
#   check-work-dir   the work directory of check-release-integrity.sh (reads results.tsv and context.env)
#   out-dir          where to write the two output files (created if needed)
#
# Writes to out-dir:
#   results.tsv  the results with findings that are still inside a grace period turned into PENDING (and a GONE before
#                the release reached Maven Central into NOTE), for summarize-integrity-results.sh
#   alerts.tsv   one line per alert: destination (team or bots), class, release, channel, file, detail
#
# Alerts: MISMATCH, and GONE after the release reached Maven Central, go to team. So does the signed SHA256SUMS missing
# from a release past its grace period, which is turned into a MISMATCH: without it nothing can be verified, and
# removing it would hide tampering. ANOMALY, CHECK_FAILED, and the other MISSING findings past their grace periods go
# to bots. OK, NOTE, NO_BASELINE and PENDING never alert.
#
# Grace periods (seconds), measured without any stored state:
#   BASELINE_GRACE_SECONDS  the signed SHA256SUMS missing from the release, from when the release was published (2 hours)
#   MAVEN_GRACE_SECONDS     files missing from Maven Central, from when the release was published (72 hours)
#   S3_GRACE_SECONDS        files missing from S3 or the CDN, from when the release reached Maven Central (6 hours),
#                           because the S3 copy downloads from Maven Central. While Maven Central lacks the release,
#                           S3 files are expected to be missing

BASELINE_GRACE_SECONDS=${BASELINE_GRACE_SECONDS:-7200}
MAVEN_GRACE_SECONDS=${MAVEN_GRACE_SECONDS:-259200}
S3_GRACE_SECONDS=${S3_GRACE_SECONDS:-21600}

NOW=$(date +%s)
if [ "$1" = "--now" ]; then
  [ $# -ge 2 ] || { echo "Usage: $0 [--now epoch] release-tag check-work-dir out-dir"; exit 1; }
  NOW=$2
  shift 2
fi
if test $# -ne 3
  then
    echo "Usage: $0 [--now epoch] release-tag check-work-dir out-dir"
    exit 1
  fi

RELEASE_TAG=$1
RESULTS=$2/results.tsv
CONTEXT=$2/context.env
OUT_DIR=$3
mkdir -p "${OUT_DIR}"
: > "${OUT_DIR}/results.tsv"
: > "${OUT_DIR}/alerts.tsv"

context_value() {
  awk -F= -v key="$1" '$1 == key { print $2 }' "${CONTEXT}" 2> /dev/null | sort -n | head -1
}
PUBLISHED_AT=$(context_value published_at)
MAVEN_SINCE=$(context_value maven_since)

hours() {
  echo $(( $1 / 3600 ))
}

# emit <class> <channel> <file> <detail>: a line of the effective results
emit() {
  printf '%s\t%s\t%s\t%s\n' "$1" "$2" "$3" "$4" >> "${OUT_DIR}/results.tsv"
}

# alert <destination> <class> <channel> <file> <detail>
alert() {
  printf '%s\t%s\t%s\t%s\t%s\t%s\n' "$1" "$2" "${RELEASE_TAG}" "$3" "$4" "$5" >> "${OUT_DIR}/alerts.tsv"
}

# pending_or_alert <class> <destination> <channel> <file> <detail> <since epoch> <grace seconds> <what the grace is measured from>
# A MISSING finding is PENDING until the grace period has passed, then it is an alert of the given class for the given
# destination.
pending_or_alert() {
  local CLASS=$1 DESTINATION=$2 CHANNEL=$3 NAME=$4 DETAIL=$5 SINCE=$6 GRACE=$7 FROM=$8 ELAPSED
  if [ -n "${SINCE}" ]; then
    ELAPSED=$((NOW - SINCE))
    if [ ${ELAPSED} -lt ${GRACE} ]; then
      emit PENDING "${CHANNEL}" "${NAME}" "${DETAIL} (pending: $(hours ${ELAPSED}) h since ${FROM}, grace period is $(hours ${GRACE}) h)"
      return
    fi
    DETAIL="${DETAIL} ($(hours ${ELAPSED}) h since ${FROM}, grace period is $(hours ${GRACE}) h)"
  fi
  emit "${CLASS}" "${CHANNEL}" "${NAME}" "${DETAIL}"
  alert "${DESTINATION}" "${CLASS}" "${CHANNEL}" "${NAME}" "${DETAIL}"
}

if [ ! -s "${RESULTS}" ]; then
  emit CHECK_FAILED check results "no results were produced, so the check didn't finish"
  alert bots CHECK_FAILED check results "no results were produced, so the check didn't finish"
  exit 0
fi

while IFS=$'\t' read -r CLASS CHANNEL NAME DETAIL || [ -n "${CLASS}" ]; do
  case "${CLASS}" in
    MISMATCH)
      emit "${CLASS}" "${CHANNEL}" "${NAME}" "${DETAIL}"
      alert team "${CLASS}" "${CHANNEL}" "${NAME}" "${DETAIL}" ;;
    GONE)
      if [ -n "${MAVEN_SINCE}" ]; then
        emit "${CLASS}" "${CHANNEL}" "${NAME}" "${DETAIL}. The release reached Maven Central, so this isn't a scrapped pre-release"
        alert team "${CLASS}" "${CHANNEL}" "${NAME}" "${DETAIL}. The release reached Maven Central, so this isn't a scrapped pre-release"
      else
        emit NOTE "${CHANNEL}" "${NAME}" "${DETAIL}. It never reached Maven Central, so this is normal for a scrapped pre-release"
      fi ;;
    MISSING)
      case "${CHANNEL}" in
        github) pending_or_alert MISMATCH team "${CHANNEL}" "${NAME}" "${DETAIL}. Without it nothing in this release can be verified" "${PUBLISHED_AT}" "${BASELINE_GRACE_SECONDS}" "the release was published" ;;
        maven) pending_or_alert "${CLASS}" bots "${CHANNEL}" "${NAME}" "${DETAIL}" "${PUBLISHED_AT}" "${MAVEN_GRACE_SECONDS}" "the release was published" ;;
        s3|cdn)
          if [ -z "${MAVEN_SINCE}" ]; then
            emit PENDING "${CHANNEL}" "${NAME}" "${DETAIL} (pending: the S3 copy waits for the release to reach Maven Central)"
          else
            pending_or_alert "${CLASS}" bots "${CHANNEL}" "${NAME}" "${DETAIL}" "${MAVEN_SINCE}" "${S3_GRACE_SECONDS}" "it reached Maven Central"
          fi ;;
        *)
          emit "${CLASS}" "${CHANNEL}" "${NAME}" "${DETAIL}"
          alert bots "${CLASS}" "${CHANNEL}" "${NAME}" "${DETAIL}" ;;
      esac ;;
    ANOMALY|CHECK_FAILED)
      emit "${CLASS}" "${CHANNEL}" "${NAME}" "${DETAIL}"
      alert bots "${CLASS}" "${CHANNEL}" "${NAME}" "${DETAIL}" ;;
    OK|NOTE|NO_BASELINE)
      emit "${CLASS}" "${CHANNEL}" "${NAME}" "${DETAIL}" ;;
    *)
      # A line in an unknown format must not be dropped.
      emit CHECK_FAILED check results "malformed result line: ${CLASS} ${CHANNEL} ${NAME} ${DETAIL}"
      alert bots CHECK_FAILED check results "malformed result line: ${CLASS} ${CHANNEL} ${NAME} ${DETAIL}" ;;
  esac
done < "${RESULTS}"
