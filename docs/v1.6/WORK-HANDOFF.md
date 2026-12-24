# ChatGPT Work — implementation handoff

This is a staged engineering handoff, not permission to publish code or modify a running client. Use [overview](README.md), [specification](ENGINEERING-SPEC.md) and [backlog](IMPLEMENTATION-BACKLOG.md) as starting documents. The public planning branch deliberately does not contain the newer local development code. A higher plan or longer reasoning effort does not itself grant machine, repository or live client access; the maintainer must provide authorized access to the correct checkout or approved source branch. No credentials in prompts, code, commits or logs.

## Suggested kickoff prompt (copy into Work)

> Implement the Crab Training Lab v1.6 High-Performance XP Optimization Engine in dependency-ordered, reviewable stages using docs/v1.6/ENGINEERING-SPEC.md and IMPLEMENTATION-BACKLOG.md. The design baseline is local develop v1.5.23-dev (2437ed1), with local project review commit 1788e04. Public main is the earlier submitted melee release; the planning branch is documentation only. Locate and verify the authorized development checkout first. If unavailable, report exactly what access or source is missing; do not implement against the wrong source or publish unreviewed code to solve access.
>
> Start at P0. Run the existing baseline tests and profile the actual full-catalog Ranged/Magic workload. Use evidence to choose the first optimization. Preserve existing supported mechanics, UI functionality, attribution and read-only behavior. Improve Worn path and explicit partial estimates, then indexed data, shared accessory frontiers, safe mathematical pruning, compact scoring, semantic caches, incremental UI, and only measured bounded parallelism. No full rewrite, native runtime, external optimizer, or game automation. Keep comprehensive functional gear for its relevant skill, including niche equipment; do not recommend unrelated melee gear for Ranged/Magic. Never conflate DPS with XP, guess mechanics/unlocks, or treat missing price as free. A supported-model exact result is distinct from independently verified game accuracy.
>
> For every work package, inspect existing code and instructions, state the proposed change and invariants, implement the smallest coherent change, add focused tests and reference/exhaustive parity checks, run the full applicable build, record measured before/after benchmarks on identical fixtures and commit locally when clean. Keep a work ledger with completed, blocked and next tasks; report test counts, benchmark methodology, measured trade-offs and rollback. Do not claim a test passed or an optimization was faster unless the result is observed. If a test fails, diagnose and fix; do not weaken it to pass. Unknowns must remain explicit.
>
> Do not change main, the submitted Plugin Hub release, public code, version/release tags, source licensing, external services or real game state without separate approval. No gear purchases for testing. Use local dev branches; preserve original baseline. If unavailable gear requires live confirmation, record it and continue independent reference/fixture tests. Once scaling and correctness gates are met, resume comprehensive coverage, economics, level-aware progression, UX and release preparation. Treat all performance targets as proposed until measured.

## Work execution checklist

1. Read current repository instructions, README, architecture, coverage/validation, current roadmap and notices; reconcile historical notes with actual code. Verify branch/commit and clean state before edits.
2. Check environment; use project build wrapper / compatible JDK and existing pinned references, not an arbitrary network dependency. Keep Java 11 runtime target. Benchmark in controlled environment. Do not needlessly modify host or client settings.
3. Keep plan updated with task IDs, dependencies, status and evidence. Focus on a meaningful coherent batch. Parallelize only independent tasks with no conflicting file writes, same baseline and clear integration owner; never run Gradle tasks that collide in same working tree.
4. For each checkpoint capture commands/output, regression/reference/exhaustive tests, before/after same-workload metrics, exactness and known gaps. Record failure and resolution, not only final success.
5. Commit locally with descriptive messages; review diff, no secrets/binaries/private bank data, no unwanted license modifications. A green build is not license clearance or real gameplay validation.
6. Stop at genuine access, model, rights or manual-QA blocker; report remaining work and safe partial progress. No claims of background work outside actual Work execution. No indefinite promises or arbitrary time estimates.
7. Require explicit maintainer approval for public development-source synchronization, merge, release or changes to Plugin Hub PR; planning documents may be publicly accessible without publishing the implementation.

## Status report template

- Work package / branch / commit:
- Goal and files changed:
- Baseline and comparable benchmark methodology:
- Actual measured before/after (wall, CPU, allocation/heap, counts):
- Tests: focused, full, independent and exhaustive (counts, failures):
- Exactness and coverage changes:
- Known limitations and assumptions:
- Release/license/security boundaries unchanged:
- Rollback point:
- Next dependency / blockers:

## Definition of done

Not "all files rewritten" or "more items." A responsive, exact-for-modeled-input, comprehensively relevant-skill XP planner with explicit uncertainty, independent verification, finite resource costs, user-friendly alternatives and regression-tested behavior. The initial v1.6 milestone prioritizes performance and accuracy; longer-term roadmap items remain staged and require acceptance evidence.
