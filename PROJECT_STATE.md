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

- **FITUR/BUG:** Batch229, dialog info video ikut memudar (rekaman pengguna): dialog dan statusnya dikeluarkan dari `AnimatedVisibility` (`SwipeScreenCard.kt`). Batch228, dialog info video (`VideoInfoDialog.kt` baru, `SwipeScreenCard.kt`). Status konversi dikenali dari folder `Movies/Snaply` dan pola nama `_1080p_<id>.mp4`; berkas yang diganti nama atau dipindah tidak dikenali. Batch227, permintaan pengguna: salinan cache diganti konversi permanen 1080p HEVC 6 Mbps ke `Movies/Snaply` (`VideoProxy.kt`, `VideoProxyPanel.kt`, `VideoProxyService.kt`; 3 berkas karena kontrak hasil berubah). Batas 2 GB Batch226 dihapus; berkas sementara lama dibuang saat konversi baru. Batch226, video 9:33 ditolak (tangkapan layar pengguna): cache `video_proxy` naik 500 MB ke 2 GB, wake lock 3 jam, tombol utama diperjelas (`VideoProxy.kt`, `VideoProxyPanel.kt`, `VideoProxyService.kt`). Batch225, ekspor 1080p jadi layanan latar depan (`VideoProxyService.kt` baru, `VideoProxyPanel.kt`, `AndroidManifest.xml` disetujui pengguna; 3 berkas karena kontrak status ekspor berubah). Satu ekspor dalam satu waktu. Batch224, 30 fps dicabut (`VideoProxy.kt`). Log Batch223: 30 fps 47 dtk; acuan 60 fps 50,3 dtk; paralel 48,9 dtk. Kesimpulan: batasnya decode HEVC software; jangan coba lagi paralel atau penurunan fps. Batch223, percobaan salinan 30 fps (`VideoProxy.kt`, `FrameDropEffect` 30 fps, nama cache baru `_30fps`, durasi ekspor dicatat tag `VideoProxy`). Acuan 60 fps: 50,3 dtk. Bila tidak jauh lebih cepat, kembalikan 60 fps. Batch222, paralel Batch221 dicabut (`VideoProxy.kt`). Terukur dari log: satu jalur 50,3 dtk (Batch220), paralel 48,9 dtk (Batch221), video yang sama diasumsikan. Dugaan batasnya decode HEVC software; jangan coba paralel lagi. Perekam layar berhenti sendiri saat ekspor Batch221 (laporan pengguna; penyebab belum terbukti, log tidak memuat perekam). Batch221, percepatan salinan 1080p (`VideoProxy.kt`, `VideoProxyPanel.kt`): dua Transformer paralel dipotong di bingkai kunci, disambung `MediaMuxer` dengan audio asli; gagal = ulang satu jalur. Persen dari bingkai terolah. Acuan sebelum perubahan (rekaman + log 24-12 08:19): video 18 dtk 2160x2160@60 butuh sekitar 50 dtk, tertahan di 99% sekitar 9 dtk. Percepatan belum diukur. Sebelumnya: Batch220, salinan 1080p gagal `ERROR_CODE_DECODING_FORMAT_UNSUPPORTED` (log Batch219 24-12 07:59): `DefaultDecoderFactory` media3 1.4.1 bawaannya tanpa fallback; kini `setEnableDecoderFallback(true)` (`VideoProxy.kt`; diperiksa di sumber 1.4.1). Decoder software, jadi penyalinan bisa lebih lambat dari durasi video (dugaan). Sekaligus temuan run 62: SpotBugs 6 (`VideoProxy.kt`, `MainActivity.kt`), lint 2 (`VideoProxy.kt`, `SwipeScreenCard.kt`); 3 berkas karena temuan CI. Batch219, pesan batas API GitHub (`UpdateChecker.kt`). Batch218 sudah dirilis CI sebagai v1.0.332 (belum diuji di perangkat). Batch218, salinan putar 1080p (`VideoProxy.kt`, `VideoProxyPanel.kt`, `SwipeScreenCard.kt`, Gradle `media3-transformer`+`effect` 1.4.1; 4 berkas karena fitur dan dependensi baru). Cache `video_proxy` maks 500 MB; salinan dari video yang sudah dihapus tetap ada sampai tergusur. Belum dikompilasi atau diuji. Batch217, menu kecepatan pemutar 0,25x–2x (`SwipeScreenCard.kt`). Batch216, thumbnail video hitam/kosong: bingkai dicari di 10%, 35%, 60% durasi bila thumbnail sistem gagal atau gelap (`GalleryCleanerApp.kt`). Batch215, refresh layar di laporan dibaca 1 detik setelah laporan dipicu (`LogCollector.kt`). Batch214, refresh tinggi hanya saat disentuh + 3 detik (`MainActivity.kt`); dialog dan bottom sheet punya jendela sendiri sehingga sentuhannya tidak memicu; belum diuji di perangkat. Batch213, baris `Displayed` ada di buffer `main` (Android 16), jadi `ShellTask.STARTUP` membaca `main,system`. Batch212, bagian Aplikasi, Perangkat, dan Performa di laporan log (`LogCollector.kt`). Batch211, kompilasi `speed` otomatis sekali per pemasangan lewat Shizuku (`GalleryCleanerApp.kt`, tag galat `AppEngine`); berlaku setelah app dibuka ulang. Batch210, menu digulir tersendat: `ReliefEngine.kt` tidak lagi memakai `clipPath` untuk bentuk bundar; belum diukur di perangkat. Sisa dugaan: ekstrusi berlapis (overdraw) dan belum ada Baseline Profile (butuh izin ubah Gradle). Batch209, kontrol putar di tengah layar dan baris atas diberi jarak bilah status. Batch208, tombol rotasi video: otomatis, lanskap, potret. Batch207, video (`SwipeScreenCard.kt`): kecerahan tidak lagi dipaksa 50% saat video dibuka (ditemukan dari kode); bingkai jatuh (>= 10) dan galat pemutar dicatat dengan tag `VideoPlayer`.
- **STATUS:** `NOT_VERIFIED`. Batch229 tidak dikompilasi.
- **TERBUKTI DARI LOG PERANGKAT (Batch205, 23-12 19:38):** APK terpasang, tidak ada crash atau galat baru. Mode kompilasi `verify` setelah pembaruan.
- **BERIKUTNYA:** baca laporan CI Batch227; di perangkat cek hasil di Galeri, kualitas gambar, suara, arah potret, dan Batal saat menyimpan. Perbaiki `MainActivity.kt:105`.
- **BUG TERBUKA:** `getFrameAtTime: videoFrame is a NULL pointer` x43 (thumbnail video, log Batch211). video tersendat (penyebab belum diketahui). `ClassCastException` (`f2.N6` ke `f2.K6`) dari versi lama, tidak muncul lagi sejak log Batch203.
