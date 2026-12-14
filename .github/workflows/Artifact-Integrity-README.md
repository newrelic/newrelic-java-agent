# Artifact Integrity Check

Check `.github/workflows/Artifact-Integrity-Check.yml` for what is current. This document describes the design and the behavior as built, with the schedules enabled.

## What it is for

After a release is published, its files live in three places: the GitHub release, Maven Central, and the New Relic download site (an S3 bucket, `nr-downloads-main`, served through the Cloudflare CDN at `download.newrelic.com`). The Artifact Integrity Check detects tampering with the published files after the fact.

It compares what is published with a baseline that cannot be altered without detection: the `SHA256SUMS` file that `publish_release.yml` signs with Sigstore (keyless, using the workflow's GitHub identity) and attaches to the GitHub release. Releases from 9.6.0 on have it. Earlier releases have no baseline and are not checked.

**Covered:** the main agent jar and zip, their aliases on the download site (`newrelic.jar`, `newrelic-agent.jar`, `newrelic-java.zip`), the agent pom, `newrelic.yml` (through the zip), the `SHA256SUMS` files themselves, and the `index.html` directory pages (for where their links lead).

**Not covered:** other Maven artifacts such as sources, javadoc and the other modules, and releases before 9.6.0.

## The workflow

`Artifact Integrity Check` (`.github/workflows/Artifact-Integrity-Check.yml`). Read-only permissions (`contents`, plus `attestations: read` for the check job).

### Triggers

| Trigger | What it runs |
|---|---|
| Every 15 minutes (`*/15 * * * *`) | quick-audit |
| Once a day, 17:17 UTC (`17 17 * * *`) | full-audit |
| Manual (`workflow_dispatch`) | the mode and release chosen in the inputs |

Scheduled runs only happen on the default branch (`main`), and only in repositories owned by `newrelic`, not in forks. The schedule that fired decides the mode.

The cron expressions appear in three places that must stay in step: the `schedule:` lines under `on:`, `QUICK_AUDIT_SCHEDULE` and `FULL_AUDIT_SCHEDULE` in the workflow's `env`, and the cron literal in `run-name`. GitHub doesn't allow variables in cron lines, and `run-name` can't read `env`. The `run-name` literal puts the mode in the run title, which is how a quick-audit run recognizes a running full-audit. A run from a schedule that matches neither constant fails with an error.

To stop all scheduled runs, comment out the `schedule:` block. Manual runs keep working. GitHub also disables scheduled workflows in a repository after 60 days without repository activity.

### Inputs (manual runs)

| Input | Default | What it does |
|---|---|---|
| `mode` | `quick-audit` | `quick-audit` or `full-audit`. See the next section |
| `release_tag` | empty | Check only this release, for example `v9.6.0`, whichever mode is chosen. Empty means select releases by mode |
| `notify` | off | Post alerts to Slack. Off by default so that test runs stay quiet. Scheduled runs always notify, since they have no inputs |
| `force_test_alerts` | off | Testing only. Adds one fake team alert and one fake bots alert, so Slack and the failing-run behavior can be tried. Use together with `notify`. The run ends red |

### Modes

| | quick-audit | full-audit |
|---|---|---|
| Frequency | every 15 minutes | twice a day |
| Releases | the latest | the latest and the 5 before it |
| Work | cheap checks, a few seconds | everything below, about 80 seconds per release |
| Downloads | a few small files | about 1 GB per release |
| Job timeout | 10 minutes | 60 minutes |

Release selection: non-draft, non-prerelease GitHub releases with a tag like `vX.Y.Z` matching `TAG_PATTERN` at or above 9.6.0 (`FIRST_SIGNED_VERSION`), both set in `release-integrity.conf`, newest first by publish date. The `select` job fails if none is found.

A scheduled quick-audit skips itself while a full-audit run is in progress or queued, since the full audit covers the latest release anyway. The skipped run ends green and posts nothing. Manual runs are never skipped.

### What each mode checks

**Both modes (the quick tier):**

| Area | Check | A failure is |
|---|---|---|
| GitHub | `SHA256SUMS` carries a valid Sigstore signature made by `publish_release.yml` at that release tag | MISMATCH |
| GitHub | The signing certificate says the workflow ran in the `maven-prod-publishing-gated` environment | MISMATCH |
| GitHub | The release tag still points at the commit the signing certificate names | MISMATCH |
| GitHub | That commit is on `main` | ANOMALY (maintenance-branch releases are legitimate) |
| S3 | Required files exist in the versioned folder and in `current/` | MISSING |
| S3 | Every object was modified within 10 minutes of its folder's `SHA256SUMS`. A later change is hashed on the bucket and the CDN (versioned folder only): a match is a NOTE, a difference is a MISMATCH | NOTE, MISMATCH or ANOMALY |
| Index pages | In the versioned folder and in `current/`, on the bucket and the CDN: every link stays inside the agent folders of the download site, and the page loads or runs nothing (no script, iframe, form, `base`, `link`, meta refresh, event handler or `javascript:`). A missing page is ignored | MISMATCH |
| Maven Central | The Sigstore bundle's signed digest for the jar and the zip equals the signed `SHA256SUMS` entry, and the file size equals the S3 copy | MISMATCH |

**Additionally in full-audit:**

| Area | Check | A failure is |
|---|---|---|
| Maven Central | The jar and zip are downloaded and verified: SHA-256 hash, Sigstore bundle, PGP signature (against `signing-fingerprints.txt`) and the build provenance attestation | MISMATCH |
| S3 and CDN | Every object in the versioned folder is downloaded through the bucket and through the CDN and hashed against the signed list | MISMATCH (ANOMALY for a CDN difference inside the cache window of about 5 hours) |
| S3 and CDN | The same for `current/`, but only when this release is the highest version in the bucket that has a GitHub release | same |
| `newrelic.yml` | Compared with the copy inside the verified zip | MISMATCH |

`*.html` objects are left out of the S3 listings, because the site regenerates them and the signed list has no entry for them.

### Jobs

1. **Select releases** picks the mode and the releases. Outputs the list as JSON.
2. **Check** (one job per release, in parallel) installs the Sigstore CLI, runs `check-release-integrity.sh`, then `route-integrity-results.sh`, and uploads the results as an artifact. This job does not fail on findings.
3. **Report** (uses the `release-integrity-alerts` environment for the Slack secrets) downloads the results, writes the job summary, optionally adds the test alerts, posts to Slack, and decides whether the run fails. A release whose results are missing is reported as `CHECK_FAILED`.

The run ends red when there is a team alert, or any `CHECK_FAILED` (a check that didn't run means a release wasn't verified). Other bots-channel findings leave the run green.

Concurrency: one run per mode at a time, with one waiting run kept. A quick-audit and a full-audit can overlap, except that a scheduled quick-audit skips as described above.

## Results, alerts and grace periods

### Result classes

| Class | Meaning |
|---|---|
| OK | A check passed |
| NOTE | Unusual but verified: a late-modified object was hashed and matched. Informational |
| MISMATCH | Evidence of tampering: a hash, signature, certificate claim, tag, index page link or similar does not match |
| MISSING | Something expected isn't published (yet) |
| ANOMALY | Unusual, but hashing couldn't settle it (for example a stale-looking CDN copy, a release commit not on `main`, or a late object in `current/`) |
| CHECK_FAILED | A check couldn't run (network or tool failure). Says nothing about the artifacts |
| NO_BASELINE | A release from before signed `SHA256SUMS` existed. Nothing to compare |
| GONE | The release or its tag no longer exists |
| PENDING | Created by the router: MISSING, still inside its grace period |

### Where alerts go

| Finding | Destination |
|---|---|
| MISMATCH | `#java-agent-team`, and the run fails |
| GONE, if the release had reached Maven Central | `#java-agent-team`, and the run fails (a GONE for a release that never reached Maven is a normal scrapped pre-release: a NOTE) |
| The signed `SHA256SUMS` missing from a release, after its grace period | `#java-agent-team` as a MISMATCH, and the run fails |
| ANOMALY | `#java-agent-bots` |
| Other MISSING, after its grace period | `#java-agent-bots` |
| CHECK_FAILED | `#java-agent-bots`, and the run fails |
| OK, NOTE, NO_BASELINE, PENDING | no alert |

### Grace periods

Stateless, measured from timestamps the check records. They exist because publishing is not instant.

| What is missing | Allowed for |
|---|---|
| Signed `SHA256SUMS` and its bundle on the GitHub release | 2 hours after the release was published |
| Files on Maven Central | 72 hours after the release was published (Maven publishing is a manual step) |
| Files on S3 or the CDN | 6 hours after the release reached Maven Central (the S3 copy downloads from Maven Central). While Maven doesn't have the release, S3 files are expected to be absent |

## The scripts

All are in `automation/release/`, written in bash with `jq`, and run on the GitHub-hosted Ubuntu runner or on a Mac.

### `check-release-integrity.sh [--full] <release-tag> <work-dir>`

The main check. Everything above under "What each mode checks" is done here, for one release. Flow:

1. **Baseline:** read the release from GitHub, download `SHA256SUMS` and its bundle, verify the signature with the Sigstore CLI, then check the certificate's environment and commit claims, the tag, and that the commit is on `main`. If the baseline can't be established, the script stops here and reports why.
2. **Quick tier:** list the S3 folders and run the timing check, check the index pages, compare the Maven Sigstore bundles with the signed list.
3. **Full tier (`--full`):** download from Maven Central and verify with `verify-release-artifacts.sh`, then download and hash every S3 and CDN object.
4. **Output:** write `results.tsv` (one line per finding: class, channel, file, detail) and `context.env` (the publish time and the Maven Central first-seen time, for the grace periods). Exit 0 if only OK, NOTE or NO_BASELINE, 2 if any MISMATCH, 3 otherwise.

Project settings come from `release-integrity.conf` (see the section below) and the scalar ones can be overridden with environment variables. `TIMING_WINDOW_SECONDS` (600) and `CDN_STALE_SECONDS` (18000) are set in the script.

### `route-integrity-results.sh <release-tag> <check-work-dir> <out-dir>`

Turns the check's findings into alerts. Reads `results.tsv` and `context.env`, applies the grace periods, and writes `results.tsv` (with in-grace MISSING as PENDING) and `alerts.tsv` (destination, class, release, channel, file, detail) following the routing table above. A missing or malformed results file becomes a bots `CHECK_FAILED`, never a clean result. `--now <epoch>` allows testing with a fixed clock.

### `summarize-integrity-results.sh [--mode m] [--run-url u] <tag>=<results.tsv>...`

Writes the Markdown report for the workflow's job summary: a headline verdict, a Findings table, Notes (NOTE and PENDING), a Releases table, and collapsible details per release. Text from untrusted sources (S3 key names, error output) is escaped. A missing or empty results file is shown as a failed check.

### `post-integrity-alerts.sh [--dry-run] <run-url> <alerts.tsv>...`

Posts the alerts to Slack, one message per channel, up to 15 alert lines each. Each Slack webhook belongs to a Workflow Builder workflow ("starts with a webhook") that receives three text variables: `heading`, `alerts` and `url`. The heading names the repository (`GITHUB_REPOSITORY`), since several repositories share the channels. Alert text is trimmed, and `@` is replaced so that it can't mention anyone. A missing webhook secret, or any response other than 2xx, fails the step. `--dry-run` prints the payloads without posting.

### `verify-release-artifacts.sh` and `download-central-release.sh` (existing, extended)

These already existed for the release process. `download-central-release.sh` downloads the artifacts listed in `SHA256SUMS`, with their Sigstore bundles and PGP signatures, from Maven Central. A new `ARTIFACT_NAME_PATTERN` setting limits it to some of them (the integrity check uses it for the jar and the zip). `verify-release-artifacts.sh` checks hashes, Sigstore bundles, PGP signatures and attestations. Two new options, `--complete` and `--keep-going`, let it report a verdict per file instead of stopping at the first failure. Default behavior is unchanged.

## Project settings: `release-integrity.conf`

Everything specific to one project is in `automation/release/release-integrity.conf`, a bash file that the scripts and the workflow's `select` job source. The scripts contain no artifact names, URLs or tag formats of their own. To check another repository, copy the scripts and the workflow, then edit this file, `signing-fingerprints.txt`, and the workflow's cron lines and `repository_owner` conditions. `INTEGRITY_CONFIG` points a script at a different file. All scalar settings except `TAG_PATTERN` can also be overridden from the environment; the lists can't. In file names, `@VERSION@` stands for the release version (the tag without its leading `v`).

### What the file holds

| Setting | Meaning |
|---|---|
| `TAG_PATTERN` | Regular expression (ERE) that release tags must match. The workflow applies it when it selects releases and validates the `release_tag` input; the check script accepts any tag. Tags must be `v` followed by dot-separated numbers (`v1.2.3`), because releases are compared numerically. The one scalar that can't be overridden from the environment |
| `FIRST_SIGNED_VERSION` | First release that has a signed `SHA256SUMS`. Older releases aren't checked (reported as NO_BASELINE). From this version on, a release without a signed `SHA256SUMS` is reported as MISSING |
| `RELEASE_WORKFLOW_FILE` | The workflow file that signs `SHA256SUMS`. The expected signing identity is this file at the release tag, so a signature made by any other workflow is rejected |
| `EXPECTED_ENVIRONMENT` | The GitHub environment the signing certificate must name. A different one is a MISMATCH |
| `MAVEN_BASE_URL` | The URL of the Maven group folder, without the artifactId |
| `MAVEN_FILES` | The files checked on Maven Central, as `artifactId` and `file name`, separated by a pipe character. Each must be listed in the signed `SHA256SUMS`. The full check also needs its `.sigstore.json` bundle and `.asc` on Maven Central and verifies them; the quick check compares only the bundle's digest |
| `ARCHIVE_ENTRIES` | Files that are published on their own on the S3 download site (such as `newrelic.yml`) but have no signature, bundle or `SHA256SUMS` entry of their own. Each is a copy of a file inside a signed zip, so the verified zip is what vouches for it, and the published file must be identical to that entry. Given as the published name, the zip file name and the path inside the zip, separated by pipe characters. The zip must be one of the `MAVEN_FILES`. Each is compared with the entry in the verified zip. May be empty |
| `S3_BASE_URL`, `S3_AGENT_PREFIX`, `CDN_BASE_URL`, `S3_CURRENT_FOLDER` | The optional download site: the bucket endpoint (must be publicly readable and listable), the key prefix, the CDN in front of it (must serve the same paths), and the folder that holds the latest version. Links in the `index.html` pages may only lead below the prefix |
| `S3_FILES` | The files that may be in a folder, as `name` or, for an alias, `alias=name in SHA256SUMS`. The file named in `SHA256SUMS` must be listed there, and the file on the site must have the same content. `ARCHIVE_ENTRIES`, `SHA256SUMS` and its bundle are always allowed, and `.html` files are ignored. The full check reports anything else as an ANOMALY |
| `S3_REQUIRED_VERSIONED`, `S3_REQUIRED_CURRENT` | Files that must be in the version folder and in the current folder (the current list is unused without `S3_CURRENT_FOLDER`). A missing one is MISSING, with a grace period after the release. Keep `@VERSION@` names out of the current list: that folder holds the highest version, which may not be the release being checked |

Settings that stay outside the file because they aren't project-specific: `TIMING_WINDOW_SECONDS`, `CDN_STALE_SECONDS`, the grace periods and the audit schedules.

### Optional parts

Setting `S3_BASE_URL` to nothing skips every S3, CDN and `index.html` check, which is how a project that publishes only to Maven Central would use the check. `CDN_BASE_URL` can be empty when there is no CDN, and `S3_CURRENT_FOLDER` empty when there is no folder for the latest version. An empty `ARCHIVE_ENTRIES` skips the zip-entry comparison.

The check script validates the file before doing anything: an empty required setting, an empty `MAVEN_FILES`, or S3 enabled without a prefix or required files ends the run with a message that names the setting, so a mistake in the file can't look like tampering.

### Using it in another repository

Copy these, then edit `release-integrity.conf`:

- `.github/workflows/Artifact-Integrity-Check.yml`
- in `automation/release/`: `check-release-integrity.sh`, `route-integrity-results.sh`, `summarize-integrity-results.sh`, `post-integrity-alerts.sh`, `verify-release-artifacts.sh`, `download-central-release.sh`, `release-integrity.conf` and `signing-fingerprints.txt` (the PGP keys that sign that repository's releases)

The repository must already produce what the check verifies:

- A release workflow that signs `SHA256SUMS` with Sigstore (keyless), attaches it and `SHA256SUMS.sigstore.json` to the GitHub release, runs `actions/attest` with `subject-checksums: SHA256SUMS`, and runs in a protected GitHub environment.
- Maven Central files with a `.sigstore.json` bundle and a PGP `.asc` next to each.

Still to edit by hand in the copied workflow: the cron lines, which are repeated in `run-name` and `env` because GitHub doesn't allow variables there, and the `repository_owner` conditions, which limit runs to the `newrelic` organization (not forks).

All repositories use the same Slack webhooks and the same environment name, `release-integrity-alerts`, so alerts from every repository arrive in the same two channels. That is why the alert headings name the repository. Each repository still needs its own copy of the environment and its two secrets, because environment secrets aren't shared between repositories.

### Checklist for a new repository

**In the repository's release process (before the check can work)**
- [ ] Release workflow signs `SHA256SUMS` with Sigstore (keyless) and attaches `SHA256SUMS` and `SHA256SUMS.sigstore.json` to the GitHub release
- [ ] Release workflow runs `actions/attest` with `subject-checksums: SHA256SUMS`
- [ ] Release workflow runs in a protected GitHub environment
- [ ] Maven Central files have a `.sigstore.json` bundle and a PGP `.asc` next to each

**Files to add**
- [ ] `.github/workflows/Artifact-Integrity-Check.yml`, with its cron lines and `run-name` kept in step
- [ ] `automation/release/`: the eight scripts listed above, `release-integrity.conf` and `signing-fingerprints.txt`
- [ ] `release-integrity.conf` edited for the project: tag pattern, first signed version, signing workflow file, environment, Maven group and files, and the S3 block (or `S3_BASE_URL` set to nothing)

**In GitHub settings**
- [ ] Environment `release-integrity-alerts`, with the secrets `SLACK_WEBHOOK_TEAM` and `SLACK_WEBHOOK_BOTS` (the same values as the other repositories)
- [ ] The environment's deployment branches restricted to the default branch

**Before turning on the schedules**
- [ ] A manual `quick-audit` and `full-audit` run on the latest release are green
- [ ] A manual run with `notify` and `force_test_alerts` delivers a message with the repository name to both Slack channels
- [ ] CODEOWNERS covers the workflow, the scripts, `release-integrity.conf` and `signing-fingerprints.txt`

### Keeping one copy instead

A central repository holding the scripts and a reusable workflow, with a small caller workflow and a conf file in each project, would avoid fixing the same bug in every copy. It was considered and not done. The caller would still have to hold the cron lines and the `run-name`, since schedules can't live in a reusable workflow. The central repository would become a trust anchor for every project, so callers would have to pin it by full commit SHA, and it would need CODEOWNERS and branch protection. `verify-release-artifacts.sh` and `download-central-release.sh` are also used by the release workflows, which would then depend on the central repository at release time. The current plan is to stay with copies until two or three repositories use the check, and extract then, with the conf file as the boundary.

## Setup and operation

**Slack.** Two Slack workflows (Workflow Builder, "starts with a webhook"), one posting to `#java-agent-team` and one to `#java-agent-bots`. Each defines the text variables `heading`, `alerts` and `url`, and a message such as the three variables on separate lines. Their webhook URLs are the secrets below. The URL is a credential: anyone with it can post to the channel.

**GitHub.** Environment `release-integrity-alerts` (no required reviewers or wait timers, since they would stall scheduled runs) with the secrets `SLACK_WEBHOOK_TEAM` and `SLACK_WEBHOOK_BOTS`. The environment's deployment branches should be restricted to `main`, so that only reviewed code on the default branch can use the secrets.

**Failures nobody is watching.** GitHub sends the failure notification of a scheduled run to the person who last changed the cron schedule in the workflow file, subject to their notification settings. Slack is the primary channel for alerts. Red runs are also visible in the Actions tab.

**Testing the alert path.** Run the workflow manually with `notify` and `force_test_alerts` on. Both Slack channels get a test message, and the run ends red.

**Running a check by hand.** For example `./automation/release/check-release-integrity.sh --full v9.6.0 <empty dir>` with `gh` authenticated. See the script header for the tools needed (`curl`, `jq`, `openssl`, the Sigstore CLI, and for `--full` also `unzip` and `gpg`).

## Known limits

- Releases before 9.6.0 have no signed baseline and are not checked.
- The `index.html` pages can't be hashed. Only where their links lead is checked.
- The S3 timing check relies on object modification times. S3 sets them when an object is written, so they can't be backdated, but a late change is only a signal. Content is compared by hash wherever the signed list has an entry.
- A late-modified object in `current/` is only hashed by the full-audit, and only when the release is the highest version.
- GitHub may delay or occasionally skip a scheduled run when its servers are busy, so the 15-minute cadence is approximate. The twice-daily full-audit minute (`:17`) was chosen to avoid the busy top of the hour.
- Rate limits, and a deleted tag in practice, haven't been exercised on a real schedule. Replication targets of the bucket are not checked.
