#!/bin/bash
#
# Turns the results.tsv files written by check-release-integrity.sh into a Markdown report on stdout, for the GitHub
# Actions job summary (append it to $GITHUB_STEP_SUMMARY).
#
# Usage: summarize-integrity-results.sh [--mode <name>] [--run-url <url>] <release-tag>=<results.tsv>...
#   --mode      shown in the heading, e.g. latest or previous
#   --run-url   link to the workflow run, shown under the heading
#   <tag>=<file>  one per release checked. A missing or empty results file is reported as a failed check, never as a
#                 clean one, because it means the check didn't finish.
#
# Classes NOTE (unusual but verified fine) and PENDING (not published yet, still inside its grace period) are
# informational: they are listed under Notes and don't count as findings.
#
# Always exits 0 (1 on a usage error): the check script's exit code, not this report, decides whether a run fails.

usage() {
  echo "Usage: $0 [--mode name] [--run-url url] release-tag=results.tsv..."
  exit 1
}

MODE=
RUN_URL=
while [ "${1#--}" != "$1" ]; do
  case "$1" in
    --mode) [ $# -ge 2 ] || usage; MODE=$2; shift 2 ;;
    --run-url) [ $# -ge 2 ] || usage; RUN_URL=$2; shift 2 ;;
    *) usage ;;
  esac
done
[ $# -ge 1 ] || usage

WORK=$(mktemp -d)
trap 'rm -rf "${WORK}"' EXIT
: > "${WORK}/problems"
: > "${WORK}/releases"
: > "${WORK}/no-baseline"
: > "${WORK}/notes"

# Escapes text that comes from channels we don't trust (S3 key names, error output) so it can't break the tables or
# inject Markdown or HTML into the summary.
escape() {
  printf '%s' "$1" | tr -d '\r' | tr '\n' ' ' \
    | sed -e 's/&/\&amp;/g' -e 's/</\&lt;/g' -e 's/>/\&gt;/g' -e 's/|/\\|/g' -e 's/`/'"'"'/g'
}

# How serious a class is; lower sorts first.
rank() {
  case "$1" in
    MISMATCH) echo 1 ;;
    GONE) echo 2 ;;
    ANOMALY) echo 3 ;;
    MISSING) echo 4 ;;
    CHECK_FAILED) echo 5 ;;
    NO_BASELINE|NOTE|PENDING) echo 6 ;;
    OK) echo 7 ;;
    *) echo 0 ;;
  esac
}

INDEX=0
for ARG in "$@"; do
  case "${ARG}" in *=*) ;; *) usage ;; esac
  TAG=$(escape "${ARG%%=*}")
  FILE=${ARG#*=}
  INDEX=$((INDEX + 1))
  ROWS=${WORK}/rows.${INDEX}
  : > "${ROWS}"
  COUNT_OK=0
  COUNT_PROBLEMS=0
  WORST=7
  HAS_PENDING=false
  HAS_NO_BASELINE=false

  if [ ! -s "${FILE}" ]; then
    printf '%s\t%s\t%s\t%s\t%s\n' "${TAG}" CHECK_FAILED check results "no results were produced, so the check didn't finish" >> "${ROWS}"
    printf '5\t%s\tCHECK_FAILED\tcheck\tresults\tno results were produced, so the check didn'"'"'t finish\n' "${TAG}" >> "${WORK}/problems"
    COUNT_PROBLEMS=1
    WORST=5
  else
    while IFS=$'\t' read -r CLASS CHANNEL NAME DETAIL || [ -n "${CLASS}" ]; do
      R=$(rank "${CLASS}")
      if [ "${R}" -eq 0 ]; then
        # A line that isn't in the expected format must not be silently dropped.
        DETAIL="malformed result line: ${CLASS} ${CHANNEL} ${NAME} ${DETAIL}"
        CLASS=CHECK_FAILED CHANNEL=check NAME=results R=5
      fi
      CHANNEL=$(escape "${CHANNEL}"); NAME=$(escape "${NAME}"); DETAIL=$(escape "${DETAIL}")
      printf '%s\t%s\t%s\t%s\n' "${CLASS}" "${CHANNEL}" "${NAME}" "${DETAIL}" >> "${ROWS}"
      case "${CLASS}" in
        OK) COUNT_OK=$((COUNT_OK + 1)) ;;
        NO_BASELINE) printf '%s\t%s\n' "${TAG}" "${DETAIL}" >> "${WORK}/no-baseline"; HAS_NO_BASELINE=true ;;
        NOTE|PENDING)
          printf '%s\t%s\t%s\t%s\t%s\n' "${TAG}" "${CLASS}" "${CHANNEL}" "${NAME}" "${DETAIL}" >> "${WORK}/notes"
          [ "${CLASS}" = PENDING ] && HAS_PENDING=true ;;
        *) COUNT_PROBLEMS=$((COUNT_PROBLEMS + 1))
           printf '%s\t%s\t%s\t%s\t%s\t%s\n' "${R}" "${TAG}" "${CLASS}" "${CHANNEL}" "${NAME}" "${DETAIL}" >> "${WORK}/problems" ;;
      esac
      [ "${R}" -lt "${WORST}" ] && WORST=${R}
    done < "${FILE}"
  fi

  case "${WORST}" in
    1) STATUS="MISMATCH" ;;
    2|3|4|5) STATUS="needs attention" ;;
    *)
      if [ "${HAS_PENDING}" = "true" ]; then STATUS="pending"
      elif [ "${HAS_NO_BASELINE}" = "true" ]; then STATUS="no baseline"
      else STATUS="passed"
      fi ;;
  esac
  printf '%s\t%s\t%s\t%s\t%s\n' "${INDEX}" "${TAG}" "${STATUS}" "${COUNT_OK}" "${COUNT_PROBLEMS}" >> "${WORK}/releases"
done

MISMATCHES=$(awk -F'\t' '$1 == 1' "${WORK}/problems" | wc -l | tr -d ' ')
PROBLEMS=$(wc -l < "${WORK}/problems" | tr -d ' ')

echo "## Release artifact integrity check${MODE:+: ${MODE}}"
echo
if [ "${MISMATCHES}" -gt 0 ]; then
  echo "**MISMATCH: ${MISMATCHES} finding(s) suggest a published artifact differs from its signed release.** Treat as tampering until explained."
elif [ "${PROBLEMS}" -gt 0 ]; then
  echo "**${PROBLEMS} finding(s) need attention.** None is a confirmed mismatch."
elif [ "$(awk -F'\t' '{ total += $4 } END { print total + 0 }' "${WORK}/releases")" -eq 0 ]; then
  echo "**No checks were run.** None of the releases has a signed SHA256SUMS to check against."
else
  echo "**All checks passed.**"
fi
[ -n "${RUN_URL}" ] && printf '\nWorkflow run: %s\n' "$(escape "${RUN_URL}")"
echo

if [ "${PROBLEMS}" -gt 0 ]; then
  echo "### Findings"
  echo
  echo "| Release | Class | Channel | File | Detail |"
  echo "|---|---|---|---|---|"
  sort -s -n -t "$(printf '\t')" -k1,1 "${WORK}/problems" | while IFS=$'\t' read -r _ TAG CLASS CHANNEL NAME DETAIL; do
    echo "| ${TAG} | **${CLASS}** | ${CHANNEL} | ${NAME} | ${DETAIL} |"
  done
  echo
fi

if [ -s "${WORK}/notes" ]; then
  echo "### Notes"
  echo
  echo "Not findings: pending items are still inside their grace period, and notes were unusual but checked and found fine."
  echo
  echo "| Release | Class | Channel | File | Detail |"
  echo "|---|---|---|---|---|"
  while IFS=$'\t' read -r TAG CLASS CHANNEL NAME DETAIL; do
    echo "| ${TAG} | ${CLASS} | ${CHANNEL} | ${NAME} | ${DETAIL} |"
  done < "${WORK}/notes"
  echo
fi

echo "### Releases"
echo
echo "| Release | Result | Checks passed | Findings |"
echo "|---|---|---|---|"
while IFS=$'\t' read -r _ TAG STATUS COUNT_OK COUNT_PROBLEMS; do
  echo "| ${TAG} | ${STATUS} | ${COUNT_OK} | ${COUNT_PROBLEMS} |"
done < "${WORK}/releases"
echo

if [ -s "${WORK}/no-baseline" ]; then
  echo "### No baseline"
  echo
  echo "These releases have no signed SHA256SUMS, so their artifacts could not be checked:"
  echo
  while IFS=$'\t' read -r TAG DETAIL; do
    echo "- ${TAG}: ${DETAIL}"
  done < "${WORK}/no-baseline"
  echo
fi

echo "### Details"
echo
while IFS=$'\t' read -r INDEX TAG STATUS COUNT_OK COUNT_PROBLEMS; do
  echo "<details><summary>${TAG}: ${STATUS}</summary>"
  echo
  echo "| Class | Channel | File | Detail |"
  echo "|---|---|---|---|"
  while IFS=$'\t' read -r CLASS CHANNEL NAME DETAIL; do
    echo "| ${CLASS} | ${CHANNEL} | ${NAME} | ${DETAIL} |"
  done < "${WORK}/rows.${INDEX}"
  echo
  echo "</details>"
  echo
done < "${WORK}/releases"
