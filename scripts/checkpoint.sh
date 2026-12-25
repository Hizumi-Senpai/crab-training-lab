#!/usr/bin/env bash
# Explicitly invoked after a reviewed commit. Never auto-commit working files.
set -euo pipefail
cd -- "$(dirname -- "$0")/.."
[[ "$(git branch --show-current)" == dev/v1.7-engine ]] || { echo 'Only the v1.7 development branch can be published by this script'; exit 1; }
[[ -z "$(git status --porcelain)" ]] || { echo 'Review and commit your changes first'; exit 1; }
[[ "$(git remote get-url origin)" == 'https://github.com/Hizumi-Senpai/crab-training-lab.git' ]] || { echo 'Unexpected origin'; exit 1; }
./scripts/dev.sh clean test build
PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s scripts -p 'test_*.py'
mkdir -p logs/checkpoint
for fixture in guarded-full economic-scaling ready-candidate-bank; do
  ./scripts/dev.sh xpBench -Pfixture="$fixture" -Pruns=1 | tee "logs/checkpoint/$fixture.log"
done
python3 scripts/verify_benchmarks.py logs/checkpoint
git push origin HEAD:refs/heads/dev/v1.7-engine
