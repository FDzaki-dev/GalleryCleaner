#!/usr/bin/env bash
# Menambahkan durasi tiap job ke ringkasan run (diciutkan), lalu menghapus artifact antara lf-part-*.
# Butuh GH_TOKEN dan izin actions: write. Pakai argumen "hapus" hanya bila unggahan akhir berhasil.
set +e
{
  echo "<details>"
  echo "<summary>Lini masa job</summary>"
  echo ""
  gh api "repos/$GITHUB_REPOSITORY/actions/runs/$GITHUB_RUN_ID/attempts/$GITHUB_RUN_ATTEMPT/jobs" --paginate \
    --jq '.jobs[] | select(.completed_at != null) | "- \(.name): \((.completed_at | fromdate) - (.started_at | fromdate)) dtk (\(.conclusion))"'
  echo ""
  echo "</details>"
} >> "$GITHUB_STEP_SUMMARY"

if [ "$1" = "hapus" ]; then
  gh api "repos/$GITHUB_REPOSITORY/actions/runs/$GITHUB_RUN_ID/artifacts" --paginate \
    --jq '.artifacts[] | select(.name | startswith("lf-part-")) | .id' |
    while read -r id; do gh api -X DELETE "repos/$GITHUB_REPOSITORY/actions/artifacts/$id"; done
fi
exit 0
