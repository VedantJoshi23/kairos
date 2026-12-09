---
id: DIVERGENCE-LOG
title: "Kairos — Divergence Log"
version: 0.1.0
status: Draft
owner: Vedant Joshi
reviewers: []
created: 2026-11-02
updated: 2026-11-02
milestone: M8
category: Decision
priority: High
depends_on: []
required_by: []
related_documents: []
related_domains: []
related_features: []
related_decisions:
  - ADR-0005
  - ADR-0007
tags:
  - divergence
risk: Medium
complexity: Low
---

# Divergence Log

Save this file as `knowledge/decisions/DIVERGENCE-LOG.md`. A project
has exactly one log, and `DIV-NNN` numbers are per project
(`ADR-0007` rule 5).

A divergence is a recorded disagreement between code and a
specification that is **not yet Frozen** (`ADR-0005` rule 1). A
disagreement with a Frozen specification is not a divergence: the code
is wrong, and it is fixed or the spec is formally revised.

**Adoption entries** are the one exception (`ADR-0007` rule 2). When an
Oriveda upgrade brings a rule that existing work already breaks, the
upgrade change logs each case here as an `open` row with a **Due** date.
Such a row may name a Frozen spec. It records a known gap; it does not
make the code right. Leave Due empty for ordinary divergences.

Rules (`ADR-0005` rule 4):

- A change that introduces a divergence logs it **in the same change**.
  An unlogged divergence counts as a defect.
- A specification cannot be Frozen while it has `open` entries here.
- An `open` row against a Frozen spec needs a Due date, and no `open`
  row may pass its Due date. `scripts/validate.py --root` checks both.
- Entries are never deleted. A resolved entry keeps its history.

This is a living log, never Frozen. Its own `status` stays `Draft`.

## Entries

Slice 1 code (branch `m8/slice-1`) against Frozen specs. Each row is a
known gap with a Due date. The code is wrong until it is fixed (ADR-0005
rule 1).

| ID | Spec § | Spec says | Code does | Found in | Status | Due | Resolved |
| --- | --- | --- | --- | --- | --- | --- | --- |
| DIV-001 | `STD-CICD` rule 1; `STD-CODE` rules 1, 6 | CI runs ktlint, detekt (with the location-interpolation rule), module-boundary checks, the dependency denylist and Android Lint accessibility checks | CI runs the build, unit tests, the spec validator, the skin lint, the manifest Law 3 check and gitleaks only | `m8/slice-1` | open | 2026-11-30 | |
| DIV-002 | `STD-TESTING` rules 2, 7 | Instrumented safety-path tests (a)–(i) and coverage gates (≥90% trip domain) | JVM unit tests (58) plus one emulator launch smoke test; safety-path instrumented tests (a)–(i) and the coverage gate are still missing | `m8/slice-1` | open | 2026-11-30 | |
| DIV-003 | `FEAT-SKINNED-MAP` §3 (bootstrap) | Fetch the bootstrap file, enforce the allowlist, keep last-known-good | `ConfigResolver` is implemented and tested, but the app uses only the built-in config; no fetch or last-known-good persistence yet | `m8/slice-1` | open | 2026-11-30 | |
| DIV-004 | `STD-ACCESSIBILITY` rule 3; `FEAT-ARRIVAL-ALARM` §3 | The quest marker is distinguished by shape and label, not colour alone | Was: circles differing only by colour. Now: a filled dot labelled "You" and a hollow ring labelled "Destination" | `m8/slice-1` | code-fixed |  | 2026-11-02 |
| DIV-005 | `FEAT-LOCATION-CONSENT` §3 (withdrawal) | Consent can be withdrawn in Settings, with defined effects per kind | Was: withdrawal supported by `ConsentApi` but no Settings screen. Now: Settings › Privacy › Location consent has "Withdraw" (confirm dialog), calling `ConsentApi.withdraw(LOCATION_DISCLOSURE)`; effects unchanged (UX-11). See Notes | `m8/slice-1` | code-fixed | 2026-11-30 | 2026-12-09 |

| ID | Spec § | Spec says | Code does | Found in | Status | Due | Resolved |
| --- | --- | --- | --- | --- | --- | --- | --- |

**Status values:** `open` · `spec-updated` · `code-fixed` · `both`.
**Due:** `YYYY-MM-DD`; required for adoption entries, empty otherwise.

### Notes

Use this section only when a one-line row can't explain a resolution
(for example a divergence that led to an ADR). Head each note with its
`DIV-NNN` ID.

#### DIV-005

Resolved by UX-11 (`docs/ux/UX-BRIEF.md` §3.9): Settings › Privacy ›
Location consent shows "Agreed on <date>" or "Not agreed" and a
"Withdraw" action with a confirm dialog. Withdrawal calls
`ConsentApi.withdraw(ConsentKind.LOCATION_DISCLOSURE)`, which writes
`withdrawnAt` on the record; its effects are exactly what the existing
implementation does under FEAT-LOCATION-CONSENT §3, unchanged. A
read-only `ConsentApi.recordedAtMillis` was added for the date shown.

**Open question for the spec owner.** FEAT-LOCATION-CONSENT §3 does not
define in-app withdrawal of the location consent while a trip is
active. To avoid an undefined state on the alarm path (Law 1), the UI
disables "Withdraw" while a trip runs, with the supporting text "End
your trip to withdraw". This is a UI guard only, not a change to
withdrawal effects. The spec owner should decide whether mid-trip
withdrawal is allowed and, if so, what it does to the running trip;
the guard stays until then.
