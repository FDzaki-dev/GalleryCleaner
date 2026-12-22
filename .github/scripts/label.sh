#!/usr/bin/env bash
# Label seragam artifact: SNP_<jenis>_run_<N>_batch_<B>. Batch diambil dari entri teratas CHANGELOG.md.
set -euo pipefail
BATCH="$(grep -m1 -oE '<b>Batch[0-9]+' CHANGELOG.md | grep -oE '[0-9]+' || true)"
[ -n "$BATCH" ] || { echo "::error::Nomor batch tidak ditemukan di CHANGELOG.md."; exit 1; }
echo "LABEL=run_${GITHUB_RUN_NUMBER}_batch_${BATCH}" >> "$GITHUB_ENV"
echo "BATCH=${BATCH}" >> "$GITHUB_ENV"
