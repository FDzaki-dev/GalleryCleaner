[BRANDING_NAME: Snaply] [TERMUX_ROOT: GalleryCleaner]

# Status Proyek

[⬅️ Beranda](README.md) · [Riwayat perubahan](CHANGELOG.md) · [Peta jalan](docs/PETA_JALAN.md) · [Status lama](docs/arsip/STATUS_PROYEK_SD_BATCH150.md)

## Identitas dan aturan permanen

- Nama tampilan: **Snaply**. Repo, folder Termux, dan `rootProject.name`: `GalleryCleaner`. `applicationId` dan package: `com.example.gallerycleaner`. Jangan diubah tanpa izin eksplisit.
- Folder Termux harus persis `GalleryCleaner`.
- `versionCode`/`versionName` berasal dari `GITHUB_RUN_NUMBER`; jangan dinaikkan manual.
- Tiap sesi tampilkan batch terbaru beserta 1–2 baris pembaruan.
- Validasi hanya dari lintDebug dan detekt di CI; jangan mengklaim sudah diuji di perangkat.
- Dokumentasi aktif ditulis dalam bahasa Indonesia.
- Artifact CI berlabel `SNP_<jenis>_run_<N>_batch_<B>` (`lf-part-*` memakai awalan `lf-part-`). Batch dibaca dari entri `<b>Batch<B>` teratas di `CHANGELOG.md`, jadi entri baru wajib ditaruh paling atas.
- Aset terlindungi: berkas Gradle, `AndroidManifest.xml`, `.github/workflows/build.yml`, `.github/workflows/android-artifact.yml`, `.gitignore`, keystore (lewat secrets).
- `UpdateChecker.kt` membaca isi catatan rilis: baris berawalan `#` dan `**Full Changelog` diabaikan, lima baris pertama ditampilkan. Blok `<details>` hanya boleh muncul setelah lima butir.

<details>
<summary><b>Fakta terverifikasi</b></summary>

- Batch150 belum diverifikasi lewat CI menurut catatan terakhir.
- Batch151–152 (dokumentasi dan CI): YAML dan skrip shell diperiksa lokal; Gradle gerbang validasi, SpotBugs, dan ArchUnit belum pernah dijalankan.
- CI memakai Gradle 9.8.0 yang dipatok, `ubuntu-24.04`; cache hanya ditulis pada jalankan manual.
- Komentar kode Kotlin/Gradle dan berkas di `docs/arsip/` belum diterjemahkan.

</details>

<details>
<summary><b>Antrean pekerjaan</b></summary>

- detekt: `SwallowedException` dan `TooGenericExceptionCaught`, ditinjau satu per satu; jangan menelan `CancellationException`.
- lint: `ObsoleteSdkInt`, `PluralsCandidate`, `SelectedPhotoAccess`, `ApplySharedPref` (`MainActivity.kt:116`).
- `GradleDependency`: jangan naikkan versi tanpa instruksi (terikat Kotlin 1.9.24).
- Fitur: lihat [Peta jalan](docs/PETA_JALAN.md).

</details>

## [RESUME POINT]

- **FITUR/BUG:** Batch153, label artifact seragam.
- **STATUS:** selesai, `NOT_VERIFIED` di CI.
- **BERIKUTNYA:** baca `SNP_laporan-untuk-claude_*.txt` dari run pertama; perbaiki dulu bagian `NOT_VERIFIED` (selain `unit`), baru triase temuan.
