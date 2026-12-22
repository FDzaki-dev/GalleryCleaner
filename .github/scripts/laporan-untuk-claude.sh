#!/usr/bin/env bash
# Fan-in: menulis ringkasan job, anotasi, dan berkas laporan. Temuan hanya disertakan bila ada yang tidak lulus.
# Pakai: laporan-untuk-claude.sh <folder-hasil> <berkas-keluaran>
set +e

HASIL="$1"
KELUARAN="$2"
MAX_REPORT_BYTES=600000
BAGIAN=(archunit spotbugs detekt detekt-tipe lint unit rakit)
declare -A NAMA=([archunit]="ArchUnit" [spotbugs]="SpotBugs" [detekt]="detekt"
  [detekt-tipe]="detekt typed (detektDebug)" [lint]="lintDebug" [unit]="Tes unit"
  [rakit]="Peringatan kompilator Kotlin")
declare -A STATUS RINCIAN

LULUS=0
BARIS=()
for b in "${BAGIAN[@]}"; do
  STATUS[$b]=NOT_VERIFIED
  RINCIAN[$b]="hasil tidak ada"
  [ -s "$HASIL/$b/status.txt" ] && IFS='|' read -r STATUS[$b] RINCIAN[$b] _ < "$HASIL/$b/status.txt"
  case "${STATUS[$b]}" in
    PASS) TANDA="✅ LULUS"; LULUS=$((LULUS + 1)) ;;
    FAIL) TANDA="❌ GAGAL" ;;
    *) TANDA="⚠️ NOT_VERIFIED" ;;
  esac
  BARIS+=("${NAMA[$b]}: $TANDA (${RINCIAN[$b]})")
done
TOTAL=${#BAGIAN[@]}
IKON="✅"; [ "$LULUS" -eq "$TOTAL" ] || IKON="❌"
JUDUL="$IKON Analisis: $LULUS/$TOTAL lulus"
ARTIFACT="$(basename "$KELUARAN" .txt)"

{
  echo "$JUDUL"
  printf -- '- %s\n' "${BARIS[@]}" "Artifact: $ARTIFACT"
  for b in "${BAGIAN[@]}"; do
    [ "${STATUS[$b]}" = PASS ] && continue
    echo ""
    echo "===== ${NAMA[$b]} ====="
    if [ -s "$HASIL/$b/temuan.txt" ]; then
      head -c 70000 "$HASIL/$b/temuan.txt"
    elif [ -s "$HASIL/$b/gradle.log" ]; then
      sed -n '/What went wrong/,/\* Try:/p' "$HASIL/$b/gradle.log" | head -c 6000
      grep -E '^e: |Caused by:|Exception in thread' "$HASIL/$b/gradle.log" | head -n 40
    fi
  done
} | head -c "$MAX_REPORT_BYTES" > "$KELUARAN"

{
  echo "### $JUDUL"
  echo ""
  echo "<details>"
  echo "<summary>Rincian per alat</summary>"
  echo ""
  printf -- '- %s\n' "${BARIS[@]}" "Artifact: \`$ARTIFACT\`"
  echo ""
  echo "</details>"
  echo ""
} >> "${GITHUB_STEP_SUMMARY:-/dev/null}"

RINGKAS="$(printf '%s · ' "${BARIS[@]}")"
echo "::notice::${RINGKAS% · }"
exit 0
