[BRANDING_NAME: Snaply] [TERMUX_ROOT: GalleryCleaner]

# Status Proyek

[⬅️ Beranda](README.md) · [Riwayat perubahan](CHANGELOG.md) · [Peta jalan](docs/PETA_JALAN.md) · [Status lama](docs/arsip/STATUS_PROYEK_SD_BATCH150.md)

## Identitas dan aturan permanen

- Nama tampilan: **Snaply**. Repo, folder Termux, dan `rootProject.name`: `GalleryCleaner`. `applicationId` dan package: `com.example.gallerycleaner`. Jangan diubah tanpa izin eksplisit.
- Folder Termux harus persis `GalleryCleaner`.
- `versionCode`/`versionName` berasal dari `GITHUB_RUN_NUMBER`; jangan dinaikkan manual.
- Tiap sesi tampilkan batch terbaru beserta 1–2 baris pembaruan.
- Validasi hanya dari gerbang CI; jangan mengklaim sudah diuji di perangkat.
- Dokumentasi aktif ditulis dalam bahasa Indonesia.
- Artifact laporan Gerbang Validasi bernama `SNP_run<N>_Batch<B>`; artifact lain tetap `SNP_<jenis>_run_<N>_batch_<B>` (`lf-part-*` memakai awalan `lf-part-`). Batch dibaca dari entri `<b>Batch<B>` teratas di `CHANGELOG.md`, jadi entri baru wajib ditaruh paling atas.
- Aset terlindungi: berkas Gradle, `AndroidManifest.xml`, `.github/workflows/build.yml`, `.github/workflows/android-artifact.yml`, `.gitignore`, keystore (lewat secrets).
- `UpdateChecker.kt` membaca isi catatan rilis: baris berawalan `#` dan `**Full Changelog` diabaikan, lima baris pertama ditampilkan. Blok `<details>` hanya boleh muncul setelah lima butir.

<details>
<summary><b>Fakta terverifikasi</b></summary>

- Batch150 belum diverifikasi lewat CI menurut catatan terakhir.
- Gerbang validasi run 4 dan run 5 (Batch155 dan 156, temuan identik): ArchUnit, lintDebug, tes unit (4), dan peringatan Kotlin LULUS; SpotBugs GAGAL (794 temuan, hampir semuanya catatan `BC_*` dari bytecode Kotlin); detekt dan detektDebug GAGAL (masing-masing 5 temuan).
- Ringkasan Gradle per job muncul di run karena `setup-gradle` menulisnya secara bawaan; Batch156 mematikannya (`add-job-summary: never`), belum diverifikasi lewat CI.
- CI memakai Gradle 9.8.0 yang dipatok, `ubuntu-24.04`; cache Gerbang Validasi hanya ditulis pada jalankan manual; Build APK juga menulis cache saat push ke `main` (permintaan percepatan build).
- Komentar kode Kotlin/Gradle dan berkas di `docs/arsip/` belum diterjemahkan.

</details>

<details>
<summary><b>Antrean pekerjaan</b></summary>

- lint: keputusan `SelectedPhotoAccess` dan aturan cadangan data.
- `GradleDependency`: jangan naikkan versi tanpa instruksi (terikat Kotlin 1.9.24).
- Fitur: lihat [Peta jalan](docs/PETA_JALAN.md).

</details>

## [RESUME POINT]

- **FITUR/BUG:** Batch169, tahap 3a: target sentuh 48dp di `SwipeScreenCard` (tutup) dan `SwipeScreenGrid` (perbesar).
- **FAKTA (audit kode):** `verticalScroll` di `SwipeScreenControls`/`MainActivity` berada di dalam dialog, dibiarkan; pencarian `.blur(`/`RenderEffect` hanya menemukan komentar.
- **STATUS:** `NOT_VERIFIED` (belum dikompilasi; cek posisi kedua tombol).
- **BERIKUTNYA:** tahap 3b = state ke ViewModel (mulai dari `SettingsScreen`; mengubah kontrak data, rencanakan dulu).
