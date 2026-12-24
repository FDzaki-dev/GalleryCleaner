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

- Batch174, Gerbang Validasi run 22: 7/7 lulus, 0 temuan.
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

- **FITUR/BUG:** Batch236, rekaman 25-12: mode Terang menyilaukan di semua tema. Peredaman terpusat di `Comfort.kt` baru (skema di `Theme.kt`, tangga di `ReliefEngine.kt`, latar di `MangroveTheme.kt`); teks `ReliefTextButton` dijaga kontrasnya 4,5 (`ReliefControls.kt`). Uji: `ComfortColorTest.kt`. 5 berkas sumber karena warna Terang punya tiga sumber.
- **STATUS:** `NOT_VERIFIED`. Batch236 tidak dikompilasi, unit test belum dijalankan. Batch235 terpasang (v1.0.346), log 24-12 17:18 tanpa FATAL.
- **BERIKUTNYA (pelengkapan tema bertahap):** (1) selesai di Batch236: kontras teks aksen. (2) Synthwave: wadah cekung kisi cakrawala dengan matahari terbelah. (3) judul huruf besar. Fon dilewati atas permintaan pengguna. Di perangkat: mode Terang semua tema.
- **BUG TERBUKA:** `getFrameAtTime: videoFrame is a NULL pointer` (thumbnail video). Video tersendat (penyebab belum diketahui).
- Riwayat titik lanjut: [arsip](docs/arsip/STATUS_RESUME_SD_BATCH229.md).
