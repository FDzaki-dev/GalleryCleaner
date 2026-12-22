# Gerbang Validasi

[⬅️ Beranda](../README.md) · [Dokumentasi](README.md) · [Lihat hasil di Actions](https://github.com/FDzaki-dev/GalleryCleaner/actions/workflows/android-artifact.yml)

Acuan utama validasi proyek. Sifatnya **tidak memblokir**: temuan hanya dilaporkan dan tidak menggagalkan build atau rilis.

Alurnya: tujuh bagian berjalan paralel (fan-out), lalu digabung menjadi satu berkas `SNP_laporan-untuk-claude_run_<N>_batch_<B>.txt` (fan-in). Unduh artifact bernama sama (disimpan 7 hari) dan lampirkan ke Claude.

| Bagian | Isi |
|---|---|
| `lint` | lintDebug |
| `detekt` | detekt tanpa tipe |
| `detekt-tipe` | detekt dengan classpath aplikasi |
| `spotbugs` | SpotBugs pada kelas debug |
| `archunit` | Aturan arsitektur di `tools/static-analysis/src/test/` |
| `unit` | Uji unit (`NOT_VERIFIED` selama belum ada `app/src/test`) |
| `rakit` | assembleDebug, peringatan Kotlin, deprecation Gradle |

Status: `PASS`, `FAIL` (ada temuan), atau `NOT_VERIFIED` (tidak bisa dijalankan atau laporan hilang).

<details>
<summary><b>Berkas terkait</b></summary>

- `.github/workflows/android-artifact.yml`
- `.github/scripts/label.sh`, `analisis.sh`, `laporan-untuk-claude.sh`, `lini-masa.sh`, `classpath.init.gradle.kts`
- `config/detekt/detekt.yml`, `app/lint.xml`, `tools/static-analysis/`

Cache Gradle hanya ditulis saat workflow dijalankan manual (**Run workflow**). Jalankan manual sesekali agar build berikutnya lebih cepat.

</details>
