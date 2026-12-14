#!/bin/bash
#
# Posts the alerts written by route-integrity-results.sh to Slack: one message per destination, listing every alert
# for it, so a bad run produces at most two messages.
#
# Each webhook belongs to a Slack workflow (Workflow Builder, "Starts with a webhook") that builds the message from
# three text variables, which must exist in that workflow under exactly these names:
#   heading  the title line
#   alerts   one line per alert, separated by newlines
#   url      link to the workflow run
#
# Usage: post-integrity-alerts.sh [--dry-run] <run-url> <alerts.tsv>...
#   --dry-run  print the messages that would be posted instead of posting them
#   run-url    link to the workflow run, shown in each message
#   alerts.tsv one per release checked: destination (team or bots), class, release, channel, file, detail
#
# Environment:
#   GITHUB_REPOSITORY   named in the heading, because several repositories can post to the same channels
# The incoming webhook URLs, kept in secrets and never printed:
#   SLACK_WEBHOOK_TEAM  the channel for mismatches, which are treated as possible tampering
#   SLACK_WEBHOOK_BOTS  the channel for conditions that need a look but are not confirmed mismatches
#
# Alerts carry text from channels we don't trust (S3 key names, error output), so it is cut to a fixed length, kept to
# one line per alert, and any @ is replaced with a look-alike so it can't mention anyone.
#
# Exits 1 on a usage error, a missing webhook for a destination that has alerts, or a post that failed (after trying
# the other destination). Exits 0 otherwise, including when there are no alerts.

# Named in the heading, because several repositories can post to the same channels
REPOSITORY=${GITHUB_REPOSITORY:-unknown repository}
MAX_ALERTS_PER_MESSAGE=15
MAX_DETAIL_LENGTH=300

usage() {
  echo "Usage: $0 [--dry-run] run-url alerts.tsv..."
  exit 1
}

DRY_RUN=false
if [ "$1" = "--dry-run" ]; then
  DRY_RUN=true
  shift
fi
[ $# -ge 2 ] || usage
RUN_URL=$1
shift

for FILE in "$@"; do
  [ -f "${FILE}" ] || { echo "ERROR: ${FILE} doesn't exist"; exit 1; }
done

# Prints the variables for one destination as the webhook's JSON payload, or nothing if it has no alerts.
payload() {
  cat "$@" | jq -Rn --arg destination "${DESTINATION}" --arg run "${RUN_URL}" --arg repository "${REPOSITORY}" \
    --argjson max "${MAX_ALERTS_PER_MESSAGE}" --argjson detailMax "${MAX_DETAIL_LENGTH}" '
    def clean: gsub("[\r\n\t]"; " ") | gsub("@"; "＠");
    def cut($n): if length > $n then .[:$n] + "…" else . end;
    [inputs | select(length > 0) | split("\t") | select(.[0] == $destination)] as $rows
    | if ($rows | length) == 0 then empty else
        ($rows | length) as $count
        | (if $destination == "team"
           then "Release artifact integrity (\($repository | clean)): possible tampering (\($count) alert(s))"
           else "Release artifact integrity (\($repository | clean)): needs a look (\($count) finding(s), none a confirmed mismatch)"
           end) as $heading
        | ($rows[:$max] | map("\(.[1]) \(.[2] | clean) \(.[3] | clean): \(.[4] | clean): \(.[5:] | join(" ") | clean | cut($detailMax))")) as $lines
        | { heading: $heading,
            alerts: (($lines + (if $count > $max then ["…and \($count - $max) more, see the workflow run"] else [] end)) | join("\n")),
            url: $run }
      end'
}

STATUS=0
for DESTINATION in team bots; do
  MESSAGE=$(payload "$@") || { echo "ERROR: couldn't build the ${DESTINATION} message from the alerts"; STATUS=1; continue; }
  [ -n "${MESSAGE}" ] || continue

  if [ "${DRY_RUN}" = "true" ]; then
    echo "Would post to ${DESTINATION}:"
    echo "${MESSAGE}"
    continue
  fi

  if [ "${DESTINATION}" = "team" ]; then WEBHOOK=${SLACK_WEBHOOK_TEAM}; else WEBHOOK=${SLACK_WEBHOOK_BOTS}; fi
  if [ -z "${WEBHOOK}" ]; then
    echo "ERROR: there are ${DESTINATION} alerts but SLACK_WEBHOOK_$(echo "${DESTINATION}" | tr a-z A-Z) isn't set. Add it to the environment's secrets."
    STATUS=1
    continue
  fi
  # Redirects aren't followed: a webhook that answers with one (to a sign-in page, for example) isn't a webhook URL
  HTTP_STATUS=$(echo "${MESSAGE}" | curl -sS --max-time 30 --retry 2 -o /dev/null -w '%{http_code}' -H 'Content-Type: application/json' --data @- "${WEBHOOK}")
  case "${HTTP_STATUS}" in
    2??) echo "Posted the ${DESTINATION} alerts to Slack." ;;
    *)
      echo "ERROR: posting the ${DESTINATION} alerts to Slack failed (HTTP ${HTTP_STATUS}). Check that SLACK_WEBHOOK_$(echo "${DESTINATION}" | tr a-z A-Z) is the web request URL of a published webhook workflow (https://hooks.slack.com/triggers/...). The alerts are in the workflow run's job summary."
      STATUS=1 ;;
  esac
done
exit ${STATUS}
