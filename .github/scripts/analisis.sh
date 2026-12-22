#!/usr/bin/env bash
# Menjalankan satu bagian gerbang validasi. Selalu keluar 0; hasilnya ada di hasil/<bagian>/status.txt.
# Pakai: analisis.sh <lint|detekt|detekt-tipe|spotbugs|archunit|unit|rakit>
set +e

BAGIAN="$1"
AKAR="$(pwd)"
OUT="$AKAR/hasil/$BAGIAN"
LOG="$OUT/gradle.log"
ALAT="$AKAR/tools/static-analysis"
KELAS="$AKAR/app/build/tmp/kotlin-classes/debug"
CP_FILE="$AKAR/app/build/laporan/classpath.txt"
mkdir -p "$OUT"
MULAI=$SECONDS

selesai() { # status, rincian
  echo "$1|$2|$((SECONDS - MULAI))" > "$OUT/status.txt"
  echo "[$BAGIAN] $1 - $2"
  exit 0
}

jalankan() { gradle --no-daemon --no-build-cache --stacktrace "$@" >> "$LOG" 2>&1; }

siapkan_kelas() {
  jalankan -I "$AKAR/.github/scripts/classpath.init.gradle.kts" :app:compileDebugKotlin :app:tulisClasspath \
    || selesai NOT_VERIFIED "kompilasi debug gagal, lihat log"
  [ -d "$KELAS" ] && [ -s "$CP_FILE" ] || selesai NOT_VERIFIED "kelas atau classpath tidak terbentuk"
  echo "$ANDROID_HOME/platforms/android-35/android.jar" >> "$CP_FILE"
}

# Menulis temuan SARIF ke temuan.txt dan mencetak jumlahnya.
baca_sarif() {
  python3 -I - "$1" "$OUT/temuan.txt" <<'PY'
import json, sys
baris = []
for run in json.load(open(sys.argv[1]))["runs"]:
    for r in run.get("results", []):
        lok = (r.get("locations") or [{}])[0].get("physicalLocation", {})
        berkas = lok.get("artifactLocation", {}).get("uri", "?")
        nomor = lok.get("region", {}).get("startLine", "?")
        pesan = " ".join((r.get("message", {}).get("text") or "").split())[:240]
        baris.append(f"{r.get('level', 'warning')} | {r.get('ruleId', '?')} | {berkas}:{nomor} | {pesan}")
open(sys.argv[2], "w").write("".join(b + "\n" for b in sorted(baris)))
print(len(baris))
PY
}

nilai_sarif() { # berkas sarif, kode keluar gradle
  [ "$2" -eq 0 ] || selesai NOT_VERIFIED "gradle keluar $2"
  [ -s "$1" ] || selesai NOT_VERIFIED "laporan SARIF tidak terbentuk"
  JUMLAH="$(baca_sarif "$1")" || selesai NOT_VERIFIED "laporan SARIF tidak terbaca"
  [ "$JUMLAH" = "0" ] && selesai PASS "0 temuan"
  selesai FAIL "$JUMLAH temuan"
}

case "$BAGIAN" in
  lint)
    jalankan lintDebug
    KODE=$?
    XML="app/build/reports/lint-results-debug.xml"
    [ "$KODE" -eq 0 ] && [ -s "$XML" ] || selesai NOT_VERIFIED "lintDebug keluar $KODE atau laporan tidak ada"
    HASIL="$(python3 -I - "$XML" "$OUT/temuan.txt" <<'PY'
import sys, xml.etree.ElementTree as ET
semua = ET.parse(sys.argv[1]).getroot().findall("issue")
baris = []
for i in semua:
    l = i.find("location")
    lok = f"{l.get('file')}:{l.get('line', '?')}" if l is not None else "?"
    baris.append(f"{i.get('severity')} | {i.get('id')} | {lok} | {' '.join(i.get('message', '').split())[:240]}")
open(sys.argv[2], "w").write("".join(b + "\n" for b in sorted(baris)))
print(len(semua))
PY
)" || selesai NOT_VERIFIED "laporan lint tidak terbaca"
    [ "$HASIL" = "0" ] && selesai PASS "0 isu"
    selesai FAIL "$HASIL isu"
    ;;
  detekt)
    (cd "$ALAT" && jalankan detekt)
    nilai_sarif "$ALAT/build/reports/detekt/detekt.sarif" $?
    ;;
  detekt-tipe)
    siapkan_kelas
    (cd "$ALAT" && jalankan detektTipe -PfileClasspath="$CP_FILE")
    nilai_sarif "$ALAT/build/reports/detekt/detektTipe.sarif" $?
    ;;
  spotbugs)
    siapkan_kelas
    (cd "$ALAT" && jalankan spotbugs -PfileClasspath="$CP_FILE" -PdirKelas="$KELAS")
    nilai_sarif "$ALAT/build/reports/spotbugs/spotbugs.sarif" $?
    ;;
  archunit)
    siapkan_kelas
    (cd "$ALAT" && jalankan test -PdirKelas="$KELAS" -PfileClasspath="$CP_FILE")
    KODE=$?
    XML_DIR="$ALAT/build/test-results/test"
    ;;
  unit)
    [ -n "$(find app/src/test -name '*.kt' -o -name '*.java' 2>/dev/null)" ] \
      || selesai NOT_VERIFIED "belum ada sumber uji di app/src/test"
    jalankan testDebugUnitTest
    KODE=$?
    XML_DIR="app/build/test-results/testDebugUnitTest"
    ;;
  rakit)
    jalankan assembleDebug --warning-mode all
    KODE=$?
    grep -E '^w: ' "$LOG" | sort -u > "$OUT/peringatan_kotlin.txt"
    grep -iE 'deprecat' "$LOG" | grep -v '^w: ' | sort -u > "$OUT/gradle_usang.txt"
    [ "$KODE" -eq 0 ] && [ -n "$(find app/build/outputs/apk/debug -name '*.apk' 2>/dev/null)" ] \
      || selesai FAIL "assembleDebug keluar $KODE"
    JUMLAH="$(wc -l < "$OUT/peringatan_kotlin.txt")"
    [ "$JUMLAH" = "0" ] && selesai PASS "0"
    cp "$OUT/peringatan_kotlin.txt" "$OUT/temuan.txt"
    selesai FAIL "$JUMLAH"
    ;;
  *)
    selesai NOT_VERIFIED "bagian tidak dikenal"
    ;;
esac

# Penilaian bersama untuk hasil uji JUnit (archunit dan unit).
HASIL="$(python3 -I - "$XML_DIR" "$OUT/temuan.txt" <<'PY'
import glob, sys, xml.etree.ElementTree as ET
total, gagal, lewat, baris = 0, 0, 0, []
for f in glob.glob(sys.argv[1] + "/*.xml"):
    for t in ET.parse(f).getroot().findall("testcase"):
        total += 1
        lewat += t.find("skipped") is not None
        salah = t.findall("failure") + t.findall("error")
        if salah:
            gagal += 1
            baris.append(f"GAGAL {t.get('classname')}.{t.get('name')}\n{(salah[0].text or '')[:4000]}")
open(sys.argv[2], "w").write("\n".join(baris))
print(total, gagal, lewat)
PY
)"
read -r TOTAL GAGAL LEWAT <<< "$HASIL"
[ "${TOTAL:-0}" -gt 0 ] || selesai NOT_VERIFIED "tidak ada uji yang berjalan (gradle keluar $KODE)"
if [ "$BAGIAN" = archunit ]; then RINGKAS="$TOTAL aturan, $GAGAL pelanggaran"
else RINGKAS="$TOTAL tes, $LEWAT dilewati"; [ "$GAGAL" -eq 0 ] || RINGKAS="$RINGKAS, $GAGAL gagal"; fi
[ "$GAGAL" -eq 0 ] && [ "$KODE" -eq 0 ] && selesai PASS "$RINGKAS"
selesai FAIL "$RINGKAS"
