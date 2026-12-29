# Development workflow

GitHub dev/v1.7-engine is the shared source of truth. The initial
snapshot is based on the frozen public v1.6.0 commit and the local
9894e4d checkpoint; prior private development history is not published.
Clone or switch to this branch, use JDK 21 and Python 3, and build with
the checked-in Gradle wrapper. RuneLite client dependency is pinned
to 1.13.10 to avoid silent changes to the build environment. Update
explicitly and retest when appropriate.

Run ./scripts/dev.sh clean test build and the Python audits. For a
reviewed clean commit on dev/v1.7-engine, ./scripts/checkpoint.sh runs
tests, checks deterministic benchmark witnesses and pushes to GitHub.
There is no unattended auto-push, no auto-commit or release promotion.
Future accepted checkpoints should use this workflow. GitHub Actions
runs tests and benchmark parity on each push to dev/** and stores a
commit-specific development JAR, SHA-256 and test evidence for 30 days
if validation passes. Find the artifacts at the bottom of the
corresponding Actions run (GitHub sign-in may be required).

Timing comparisons belong on consistent local hardware, not shared CI.
Intentional changes to algorithm work counts or model results require
reviewing baseline differences and recording the reason before updating
scripts/baselines. Do not make failures pass by changing expected
values without evidence. No live game account, credentials or local
profile is required by CI.

Development artifacts are not Plugin Hub releases or certified gameplay
results. Human review, live QA and data licensing confirmation remain
outstanding; attribution is bundled. Keep v1.6.0 source and manifest
untouched unless separately approved. Do not publish secrets, local
profiles, machine-specific logs or private historical commits.

Fixes and ideas for later, and what was already looked into, are in
[FUTURE-ADDITIONS.md](FUTURE-ADDITIONS.md).
