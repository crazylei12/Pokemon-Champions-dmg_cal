# Independent Mechanics Extension Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans to implement this approved design inline.

**Goal:** Restore the previously removed continuous field mechanics without editing upstream sources.
**Architecture:** A versioned local esbuild extension transforms only the in-memory Champions mechanics and Side model. A compatibility manifest pins normalized source hashes and each transform requires exactly one anchor; upgrades must audit and update this manifest rather than silently dropping or duplicating rules.
**Tech Stack:** Node.js, esbuild, existing TypeScript facade, node:test.
**Spec:** User-approved proposal in this chat, 2026-12-03.

## Global Constraints
- Android standard main only; preserve clean upstream and existing unrelated work.
- Restore Aura Break, ally Battery/Power Spot/Steely Spirit/Flower Gift, four Ruin fields and partner Unnerve.
- Retain upstream aura, holder Steely Spirit, Punk Rock, Air Balloon, Normal Gem and automatic terrain seeds without duplication.
- No post-hoc final-damage multiplication: retain upstream fixed-point formula stages.
- Extension bundled offline; no remote runtime loading.

## Review Focus
- Absent/duplicated anchors and altered hashes reject builds with actionable errors.
- Matching Ruin holders are exempt; unrelated move categories/types stay unchanged.
- Field cloning retains partner Unnerve, berry held status and Magic Room behavior.
- Flower Gift requires effective sun and stacks with independent modifiers.
- Upstream-only cases, gas/shield behavior and seeds stay unchanged.

### Task 1: Regression contracts
- [x] Restore literal historical damage expectations; run against baseline and observe failures.
- [x] Keep upstream-equivalence tests only for non-extended conditions.
### Task 2: Versioned extension
- [x] Add tools/damage-extensions/{index.mjs,compatibility.json}; select only rules still absent upstream.
- [x] Wire extension into build-damage-engine.mjs; test checksum/anchor failures and repeated injection.
- [x] Build and pass restored damage contracts and negative/stacking controls.
### Task 3: Integration and evidence
- [x] Run npm test, Android unit tests, upstream cleanliness and git diff --check.
- [x] Document extension upgrades, restore behavior and reproducible rollback; test rollback on a separate copy.
- [x] Review diff, commit scoped changes and report verification and artifact paths.

Ruling: user approved the proposed architecture and execution; continue inline without another approval loop.

## Completion ledger
- Baseline npm test passed; historical mechanics tests then failed in four groups before implementation.
- Restored field mechanics and upgrade guards passed full npm test (69 engine/resource/extension + 10 protocol cases).
- Independent review identified restored holder Mold Breaker/Ability Shield handling and duplicated defender Aura Break field provenance; fixed with observed RED→GREEN JS and Kotlin regressions.
- Android forced unit-test rerun passed: 172 tests, 0 failures/errors/skipped.
- Rollback tested on a separate copy: original SHA-256 values restored; Power Spot probe returned baseline [32,38] rather than extended [42,49].
- Upstream source checkout stays clean; generated resource keeps the extension. No APK built or installed.
