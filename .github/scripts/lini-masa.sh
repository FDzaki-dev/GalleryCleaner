#!/usr/bin/env bash
# Menghapus artifact antara lf-part-*.
# Butuh GH_TOKEN dan izin actions: write. Pakai argumen "hapus" hanya bila unggahan akhir berhasil.
set +e

if [ "$1" = "hapus" ]; then
  gh api "repos/$GITHUB_REPOSITORY/actions/runs/$GITHUB_RUN_ID/artifacts" --paginate \
    --jq '.artifacts[] | select(.name | startswith("lf-part-")) | .id' |
    while read -r id; do gh api -X DELETE "repos/$GITHUB_REPOSITORY/actions/artifacts/$id"; done
fi
exit 0
