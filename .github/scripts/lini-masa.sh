#!/usr/bin/env bash
# Menambahkan tabel lini masa job ke ringkasan run, lalu menghapus artifact antara lf-part-*.
# Butuh GH_TOKEN dan izin actions: write. Pakai argumen "hapus" hanya bila unggahan akhir berhasil.
set +e
{
  echo "### ⏱️ Lini masa (detik; 3 langkah terlama per job, langkah dilewati tak dihitung)"
  echo ""
  echo "| Job | Total | Terlama |"
  echo "|---|---|---|"
  gh api "repos/$GITHUB_REPOSITORY/actions/runs/$GITHUB_RUN_ID/attempts/$GITHUB_RUN_ATTEMPT/jobs" --paginate --jq '.jobs[]' |
    jq -rs '
      def ts: sub("\\.[0-9]+"; "") |
        if endswith("Z") then fromdate
        else (.[0:19] + "Z" | fromdate) -
          (.[19:] | capture("(?<s>[+-])(?<h>[0-9]{2}):(?<m>[0-9]{2})")
            | (if .s == "-" then -1 else 1 end) * ((.h | tonumber) * 3600 + (.m | tonumber) * 60))
        end;
      def lama: (if .completed_at then (.completed_at | ts) else now end) - (.started_at | ts) | floor;
      [ .[] | select(.started_at != null and .conclusion != "skipped")
        | { n: .name, t: lama,
            l: ([ .steps[]? | select(.completed_at != null and .started_at != null and .conclusion != "skipped")
                  | {n: .name, d: lama} ] | sort_by(-.d) | .[0:3] | map("\(.n) \(.d)") | join(" · ")) } ]
      | (.[] | "| \(.n) | \(.t) | \(.l) |"), "| Jumlah semua job | \(map(.t) | add) | |"'
  echo ""
} >> "$GITHUB_STEP_SUMMARY"

if [ "$1" = "hapus" ]; then
  gh api "repos/$GITHUB_REPOSITORY/actions/runs/$GITHUB_RUN_ID/artifacts" --paginate \
    --jq '.artifacts[] | select(.name | startswith("lf-part-")) | .id' |
    while read -r id; do gh api -X DELETE "repos/$GITHUB_REPOSITORY/actions/artifacts/$id"; done
fi
exit 0
