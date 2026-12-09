#!/usr/bin/env bash
# Verifies that each listed source file carries a New Relic copyright header dated to the current year.
#
# Usage: check-copyright-headers.sh <file-list>
#   <file-list>  text file with one repo-relative path per line (use - for stdin)
# Env:   EXPECTED_YEAR  override the year to require (default: current year)
set -euo pipefail

file_list="${1:?usage: $0 <file-list>}"
expected_year="${EXPECTED_YEAR:-$(date +%Y)}"
header_lines=15
pattern="Copyright ${expected_year} New Relic Corporation"

failures=0
checked=0
failed_files=()
while IFS= read -r file; do
  [ -n "${file}" ] || continue
  if [ ! -f "${file}" ]; then
    echo "SKIPPED  ${file} (not found)"
    continue
  fi
  checked=$((checked + 1))
  header="$(head -n "${header_lines}" "${file}")"
  if grep -q "${pattern}" <<<"${header}"; then
    echo "OK       ${file}"
  else
    failures=$((failures + 1))
    failed_files+=("${file}")
    echo "MISSING  ${file}"
  fi
done < <(cat "${file_list}")

if [ "${failures}" -gt 0 ]; then
  echo
  echo "::error::${failures} of ${checked} file(s) lack a ${expected_year} copyright header. Failures:"
  printf '  - %s\n' "${failed_files[@]}"
  echo
  echo "Add this to the top of each file:"
  cat <<HDR
/*
 *
 *  * Copyright ${expected_year} New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
HDR
  exit 1
fi
echo "All ${checked} file(s) have a ${expected_year} copyright header."
