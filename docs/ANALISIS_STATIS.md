# Analisis Statis (detekt dan lintDebug)

[⬅️ Beranda](../README.md) · [Dokumentasi](README.md) · [Lihat hasil di Actions](https://github.com/FDzaki-dev/GalleryCleaner/actions/workflows/build.yml)

Acuan utama validasi proyek. Sifatnya **tidak memblokir**: temuan hanya dilaporkan dan tidak menggagalkan build atau rilis.

| Berkas | Fungsi |
|---|---|
| `config/detekt/detekt.yml` | Aturan detekt 1.23.6 di atas aturan bawaan |
| `tools/static-analysis/` | Build Gradle terpisah untuk detekt |
| `app/lint.xml` | Tingkat keparahan Android Lint |
| `app/build.gradle.kts` (blok `lint {}`) | Laporan HTML, XML, dan SARIF |
| `.github/workflows/build.yml` (job `static-analysis`) | Menjalankan keduanya dan mengunggah laporan |

Hasilnya diunggah sebagai artifact `Snaply_static-analysis-reports_run<N>`; mulai baca dari `SNAPLY.txt`.

<details>
<summary><b>Fokus aturan</b></summary>

- **potential-bugs:** keamanan null, locale implisit, kode tak terjangkau.
- **exceptions:** pengecualian yang tertelan atau terlalu umum.
- **coroutines:** `GlobalScope`, `Thread.sleep`, `runCatching` yang menelan pembatalan.
- **empty-blocks** dan **performance:** aturan bawaan.

Dimatikan: `comments`, `complexity`, `naming`, `style` (banyak temuan palsu pada `@Composable`) serta `InjectDispatcher` (proyek memakai `Dispatchers.IO`/`Default` secara langsung).

</details>
