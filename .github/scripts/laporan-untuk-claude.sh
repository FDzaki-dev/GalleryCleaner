#!/usr/bin/env bash
# Fan-in: menggabungkan hasil semua bagian menjadi satu berkas laporan-untuk-claude.txt. Selalu keluar 0.
# Pakai: laporan-untuk-claude.sh <folder-hasil> <berkas-keluaran>
set +e

HASIL="$1"
KELUARAN="$2"
MAX_REPORT_BYTES=600000
MAKS_BAGIAN=70000
BAGIAN=(lint detekt detekt-tipe spotbugs archunit unit rakit)
declare -A STATUS RINCIAN DURASI

AKHIR=PASS
for b in "${BAGIAN[@]}"; do
  if [ -s "$HASIL/$b/status.txt" ]; then
    IFS='|' read -r STATUS[$b] RINCIAN[$b] DURASI[$b] < "$HASIL/$b/status.txt"
  else
    STATUS[$b]=NOT_VERIFIED
    RINCIAN[$b]="hasil tidak ada (job gagal atau dibatalkan)"
    DURASI[$b]="-"
  fi
  case "${STATUS[$b]}" in
    PASS) ;;
    FAIL) AKHIR=FAIL ;;
    *) [ "$AKHIR" = PASS ] && AKHIR=NOT_VERIFIED ;;
  esac
done

cuplik() { # judul, berkas, jumlah byte, head|tail
  [ -s "$2" ] || return
  echo "--- $1 ---"
  "$4" -c "$3" "$2"
  echo ""
  [ "$(wc -c < "$2")" -gt "$3" ] && echo "[dipotong: $(wc -c < "$2") byte, ditampilkan $3]"
}

{
  echo "===== PENANDA PROYEK ====="
  echo "PROYEK : Snaply"
  echo "REPO   : ${GITHUB_REPOSITORY}"
  echo "LABEL  : SNP_run_${GITHUB_RUN_NUMBER}_batch_${BATCH:-?}"
  echo "RUN    : #${GITHUB_RUN_NUMBER} (percobaan ${GITHUB_RUN_ATTEMPT})"
  echo "BRANCH : ${GITHUB_REF_NAME}"
  echo "COMMIT : ${GITHUB_SHA}"
  echo "WAKTU  : $(date -u '+%Y-%m-%d %H:%M:%S') UTC"
  echo ""
  echo "===== GERBANG VALIDASI: $AKHIR ====="
  for b in "${BAGIAN[@]}"; do
    printf '%-12s %-13s %s (%s dtk)\n' "$b" "${STATUS[$b]}" "${RINCIAN[$b]}" "${DURASI[$b]}"
  done
  echo ""
  echo "===== LINGKUNGAN ====="
  cat "$HASIL"/rakit/lingkungan.txt 2>/dev/null || echo "NOT_VERIFIED"
  for b in "${BAGIAN[@]}"; do
    echo ""
    echo "===== $b: ${STATUS[$b]} ====="
    cuplik "temuan" "$HASIL/$b/temuan.txt" "$MAKS_BAGIAN" head
    cuplik "peringatan Kotlin" "$HASIL/$b/peringatan_kotlin.txt" 30000 head
    cuplik "deprecation Gradle" "$HASIL/$b/gradle_usang.txt" 15000 head
    [ "${STATUS[$b]}" != PASS ] && cuplik "ekor log" "$HASIL/$b/gradle.log" 8000 tail
  done
} > "$KELUARAN.tmp"

head -c "$MAX_REPORT_BYTES" "$KELUARAN.tmp" > "$KELUARAN"
rm -f "$KELUARAN.tmp"

{
  echo "### Gerbang validasi: $AKHIR · SNP run_${GITHUB_RUN_NUMBER} batch_${BATCH:-?}"
  echo ""
  echo "<details>"
  echo "<summary>Status per bagian</summary>"
  echo ""
  echo "| Bagian | Status | Rincian | Detik |"
  echo "|---|---|---|---|"
  for b in "${BAGIAN[@]}"; do
    echo "| $b | ${STATUS[$b]} | ${RINCIAN[$b]} | ${DURASI[$b]} |"
  done
  echo ""
  echo "</details>"
} >> "${GITHUB_STEP_SUMMARY:-/dev/null}"
exit 0
