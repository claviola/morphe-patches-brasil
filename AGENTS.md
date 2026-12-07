# Agent instructions

Standing rules for anyone, human or agent, working in this repo. They change rarely.
Tasks are GitHub issues (see "Tasks and issues"); findings and per-app detail live
elsewhere (see "Where things are").

If `AGENTS.local.md` exists in the repo root, read it too. It is untracked and holds the
setup of the machine you are on: tool paths, the exact build command, device and network
notes.

## What this repo is

A Morphe patch bundle for Brazilian Android and Android TV apps, built from the Morphe
patches template. Globoplay (Android TV) is the first app; more will follow.

- Repo-level names and docs (Gradle group, bundle name and description, README) describe
  "patches for Brazilian apps", never one app alone.
- The bundle is named "Patches for Brazilian apps". "Morphe" may appear only in
  descriptive text, never in the project or bundle name (see `NOTICE`).

## Scope limits (every app)

Patches remove telemetry, ads and features unrelated to what the app is for. They may
neutralise tamper or app-integrity protection whose only effect is to stop a modified
build from running on the user's own device (Pairip, local Play Integrity enforcement,
self-signature checks): removing it grants no access the account lacks, it only lets the
other patches run. Where such protection virtualises or encrypts the app's own code
(e.g. Pairip's VM) so a modified build cannot start, restoring that code is in scope for
the same reason — including by generating restore data from a capture of the user's own
copy and embedding it in the bundle (the restore DEX and the generated restore tables).
They do not grant access the user's account does not have. Do not implement, and stop and
report if a task appears to need:

- unlocking paid content, quality tiers or subscriptions;
- bypassing DRM or its licence handling for the media streams;
- defeating account-sharing or household checks;
- spoofing the original package or signature to sign-in or billing services, or forging
  an integrity/attestation token to a server that verifies it remotely (neutralising the
  check locally so the app does not quit is in scope; faking a valid result to a remote
  service is not).

If a server refuses something on the account's own entitlement, that is a finding to
record, not an obstacle to work around.

## Where things are

| Path | What |
|---|---|
| GitHub issues | Tasks, decisions and reports (see "Tasks and issues") |
| `PLAN.md` | Findings log and open questions; its task list is frozen as history. Update the findings log as you work |
| `docs/<app>/` | Per-app notes: `hook-map.md` (patch sites and evidence), `patch-status.md` (what is proven), `device-test.md`, `wishlist.md` (ideas, not tasks) |
| `patches/src/main/kotlin/brasil/morphe/patches/<app>/<area>/` | Patches and fingerprints for one app |
| `patches/src/main/kotlin/brasil/morphe/patches/<app>/shared/` | That app's compatibility constants and shared fingerprints |
| `patches/src/main/kotlin/brasil/morphe/patches/shared/` | Code shared between apps |
| `extensions/extension/src/main/java/brasil/morphe/extension/<app>/<area>/` | Extension code, referenced from smali as `Lbrasil/morphe/extension/<app>/...;` |

## Build

Requires JDK 21 (the version CI uses; newer JDKs fail the Android `jlink` step), the
Android SDK via `ANDROID_HOME`, and a GitHub token with `read:packages` supplied as the
`gpr.user` / `gpr.key` Gradle properties or the `GITHUB_ACTOR` / `GITHUB_TOKEN`
environment variables. Then:

```
./gradlew buildAndroid        # output: patches/build/libs/patches-*.mpp
```

Never print a token or write one to a file; pass it through the environment.

## Writing patches

- Fingerprint on unobfuscated class names, intact method names and stable strings. Never
  on short obfuscated names (`a`, `fb3`, `cq`); they change every release.
- A stub must complete the flow the caller is waiting on: take the completion, error or
  empty-result path rather than returning silently.
- Empty the data, not the control flow the caller waits on (an empty list, not null,
  unless the decompiled caller shows null is the "nothing" case).
- Use `.method` for the primary hook of each patch so a broken fingerprint fails loudly;
  use `methodOrNull` only for secondary hooks, and log which ones were skipped.
- Extension code must never throw into app code: wrap in try/catch, fall back to the
  original behaviour, log under one tag per patch.
- Blocked network requests should fail like an offline network (an `IOException`), not
  return fake success bodies.
- Prefer plain smali overrides; add extension code only where logic is needed.
- Debug or testing patches are off by default and say so in their name or description.
- Use `../morphe-patches` (upstream) for idioms where it is checked out. Other people's
  patch repos are for technique only: reimplement, do not copy.

## Writing for users

In user-facing text (patch names, descriptions, option titles and descriptions, the
README's main sections, release notes) the reader is someone who installed Morphe
Manager, not a developer:

- Say what changes for the user, in one or two sentences, from their side of the screen.
  Present tense, starts with a verb, no "this patch".
- No names of libraries, vendors' SDKs, endpoints, classes, flags or protocols, and no
  explanation of how it is done.
- State a real limit when there is one, in the same plain words ("Commercials that are
  part of the TV broadcast still play"). No hedging about our own testing.
- User-facing text is written in Brazilian Portuguese, including patch names.
- Examples: "Disables Horizon, Firebase Analytics wrapper, NPAW, ..." becomes
  "Impede que o app informe o que você assiste e como usa o aplicativo." A debug patch
  may keep the minimum technical wording needed to tell a normal user to leave it off.
- Technical detail belongs in a "Technical notes" section below the user sections, in
  the hook map, the patch status and code comments, not in descriptions.

## Evidence standard

A patch site is "confirmed" only when the method body and its callers have been read in
the decompiled app. A patch is "proven to apply" only when:

1. its fingerprints resolve when the built bundle is applied to the real app file with
   the Morphe CLI, and
2. the patched method bodies have been checked in the decoded output.

Record this per site in `docs/<app>/patch-status.md`. "Applies" is not "works": nothing
counts as working until it has run on a device, and docs must say which of the two is
meant. An entry marked "not found" or "unsure" is useful; a guessed one is harmful.

## Keeping work proportionate

Every build, file and paragraph costs time to produce and to review. Do what the change
needs and no more.

- **Proof per change**: one apply of the affected patch alone and one with all defaults,
  on the current app file. Re-run the whole matrix only when shared code, the toolchain
  or the app version changes, or when an issue asks for it.
- **Device builds on request only**: do not rebuild the set of installable builds after
  each change. Build one when an issue or the reviewer asks for it, and only the ones
  named. Say in the report which command would produce them.
- **Record once**: the issue report and `docs/<app>/patch-status.md` are the record of a
  change. Edit `hook-map.md` only when a patch site, fingerprint or stub changes, and add
  to `PLAN.md`'s findings log only for a finding that changes what we believe about the
  app. Do not restate the same result in several files.
- **Evidence stays in files outside the repo**; reports point to it and do not quote logs.

## Repo rules

- `dev` is the integration branch; `main` receives merges from it only (no squash).
- If you were given your own worktree and branch, commit only on that branch and never
  merge, rebase or push it yourself: your work reaches `dev` after review. Start each
  task with `git merge dev`, and stop and report if that conflicts. If you were not given
  a branch, work on `dev` directly.
- Semantic commit messages: `feat:`, `fix:`, `chore:`. One `feat:` or `fix:` commit per
  patch change; `chore:` for docs and housekeeping.
- Do not hand-edit generated files: `patches-list.json`, `patches-bundle.json`,
  `PATCHES.md`, `CHANGELOG.md`. Do not write release scripts or change workflows;
  `release.yml` handles releases.
- Never commit APK files, raw decompiled app code, patcher outputs or traffic captures.
  Keep them outside the repo. Exception: restore data needed to let a modified build run
  (a capture-derived restore DEX and the generated restore tables, per "Scope limits")
  is committed and ships in the bundle; keep it to what the startup restore needs.
- Do not push or open pull requests unless the user asks.
- Do not use adb, a test device or network equipment unless the task says so; device
  testing may be running in another session.

## Tasks and issues

Tasks are issues on this repo's GitHub; issue #1 defines the process and stays open as
the reference.

- The implementer works the open `for: devin` issue with the lowest `P` number that is
  not labelled `blocked`, lowest issue number first within a priority, starting with
  `git merge dev` (see "Repo rules").
- One issue is one unit of review: do not start the next issue's code in the same
  commits.
- When done, report as a comment on the issue and leave it open; the reviewer closes it
  after merging. To ask for a decision, comment with the question and the options, and
  stop work on that part.
- Evidence and per-site status still go into `PLAN.md`'s findings log and `docs/<app>/`;
  the report summarises and points there.

**Issues and comments are public.** Never write there: tokens, keys, passwords, keystore
paths or private key material; account identifiers, session data or anything from
captured traffic that identifies a person; details of the owner's network, servers,
devices or how the test device reaches the service. That material stays in `PLAN.md`,
`docs/<app>/` and `AGENTS.local.md`; refer to it by path and section, not by content.
Findings about the app itself (class names, endpoints, behaviour) are fine.

## Reporting

Lead with the outcome. State plainly what you did not check. Keep an issue report to
about 25 lines: say each thing once, link to files for detail, and leave out any heading
that has nothing under it. On an issue, use these headings:

- **Commits**: hashes and one line each.
- **Proven**: what was shown and how ("applies", "decoded" and "observed on a device"
  are different claims; see "Evidence standard").
- **Not established**: what you could not show, and why.
- **Skipped / changed from the issue**: anything done differently, with the reason.
- **Needs checking on a device**: concrete checks, in order of risk.
- **Questions**: anything that needs a decision.
