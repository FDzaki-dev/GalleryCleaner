# Riwayat Perubahan

[⬅️ Beranda](README.md) · [Unduh APK](https://github.com/FDzaki-dev/GalleryCleaner/releases/latest) · [Riwayat lama](docs/arsip/CHANGELOG_SD_BATCH150.md)

<details open>
<summary><b>Batch239 — 2026-12-25 · Diam saat digulir</b></summary>

- Efek regang di ujung daftar dimatikan di seluruh aplikasi.
- Thumbnail tampil langsung tanpa memudar.
- Kartu yang sedang memindai menampilkan teks, bukan lingkaran berputar.

</details>

<details>
<summary><b>Batch238 — 2026-12-25 · Menu ringkas lagi, posisi gulir dipulihkan</b></summary>

- Ubin dan tombol kembali berjajar; turun baris hanya bila ada kata yang akan terbelah.
- Posisi gulir Beranda, tiap seksi, Pengaturan, kisi folder, dan Sampah dipulihkan setelah aplikasi dibuka lagi.

</details>

<details>
<summary><b>Batch237 — 2026-12-25 · Ganti tema lebih ringan, komponen Synthwave lengkap</b></summary>

- Latar tema dipanggang setengah resolusi dan disimpan untuk semua tema, tidak dirender ulang saat bolak-balik.
- Synthwave: wadah cakrawala dengan matahari terbelah di Beranda, judul halaman huruf besar.

</details>

<details>
<summary><b>Batch236 — 2026-12-25 · Mode Terang diredam, teks aksen terbaca</b></summary>

- Permukaan mode Terang di semua tema diredam agar tidak menyilaukan.
- Warna teks tombol teks digeser secukupnya bila kontrasnya kurang.

</details>

<details>
<summary><b>Batch235 — 2026-12-25 · Tombol dan ubin tidak lagi terperas</b></summary>

- Bilah aksi (Kompres, Pindahkan, Hapus), Sampah, perkenalan, ubin Beranda, Pengaturan, dan info berkas turun baris sebelum ada kata terbelah.
- Label "Hapus N yang dipilih" menjadi "Hapus N".
- Unit test baru menolak `Row` berisi beberapa tombol teks.

</details>

<details>
<summary><b>Batch234 — 2026-12-24 · Tema Synthwave Noir</b></summary>

- Tema baru Synthwave Noir di Pengaturan: warna, sudut 2dp, ekstrusi tiga lapis, latar matahari terbelah dan kisi, ukiran kartu, judul renggang dan data monospace.

</details>

<details>
<summary><b>Batch233 — 2026-12-24 · Cross-dissolve dan latar dipanggang</b></summary>

- Info berkas, penampil foto/video, serta layar izin dan perkenalan kini berganti dengan cross-dissolve.
- Latar tema dirender sekali ke gambar lalu dipakai ulang; ukiran kartu tidak dibuat ulang untuk ukuran yang sama.

</details>

<details>
<summary><b>Batch232 — 2026-12-24 · Transisi ala iOS dan ukiran kartu</b></summary>

- Halaman info berkas dan penampil foto/video kini naik saat dibuka dan turun saat ditutup.
- Kartu dan panel di semua tema mendapat ukiran tipis khas tema masing-masing.

</details>

<details>
<summary><b>Batch231 — 2026-12-24 · Info berkas satu halaman dan latar tiap tema</b></summary>

- Info foto/video kini halaman penuh yang tampil sekaligus lengkap; tidak lagi mengembang atau terpotong di bawah.
- Semua tema punya pemandangan latar sendiri sehingga halaman bermenu sedikit tidak datar.

</details>

<details>
<summary><b>Batch230 — 2026-12-24 · Lembar info berkas dan tema Nocturnal Mangrove</b></summary>

- Info foto/video jadi lembar bawah: ringkasan dua kolom, Bagikan, Buka dengan, Edit, Salin, dan Putar versi 1080p bila ada.
- Tema baru Nocturnal Mangrove di Pengaturan; pilihan tema tersimpan tidak berubah.
- Perbaikan 4 temuan SpotBugs.

</details>

<details>
<summary><b>Batch229 — 2026-12-24 · Info video tidak hilang sendiri</b></summary>

- Dialog info video tetap terbuka saat kontrol pemutar memudar; ditutup lewat Oke atau kembali.

</details>

<details>
<summary><b>Batch228 — 2026-12-24 · Info video di pemutar</b></summary>

- Tombol info di baris atas pemutar: status hasil konversi, resolusi, codec, frame rate, bitrate, durasi, ukuran, lokasi.

</details>

<details>
<summary><b>Batch227 — 2026-12-24 · Konversi permanen ke 1080p</b></summary>

- Video di atas 1080p bisa dikonversi ke 1080p HEVC dan disimpan di Galeri (Movies/Snaply); video asli tetap ada.
- Batas panjang video dihapus; yang dicek hanya ruang simpan.

</details>

<details>
<summary><b>Batch226 — 2026-12-24 · Video panjang bisa disalin</b></summary>

- Batas salinan naik dari sekitar 8 menit ke sekitar 30 menit (cache maksimal 2 GB).
- Tombol "Buat salinan 1080p" lebih jelas dan tidak muncul untuk video yang terlalu panjang.

</details>

<details>
<summary><b>Batch225 — 2026-12-24 · Salinan 1080p di latar belakang</b></summary>

- Salinan tetap dibuat walau layar video ditutup atau HP dikunci.
- Notifikasi menampilkan progres dan tombol Batal; panel diberi judul dan bilah progres.

</details>

<details>
<summary><b>Batch224 — 2026-12-24 · Salinan 1080p kembali 60 fps</b></summary>

- Mode 30 fps dicabut karena hampir tidak lebih cepat. Durasi pembuatan tetap tercatat di laporan log.

</details>

<details>
<summary><b>Batch223 — 2026-12-24 · Percobaan salinan 30 fps</b></summary>

- Salinan 1080p dibuat 30 fps; durasi pembuatannya tercatat di laporan log.

</details>

<details>
<summary><b>Batch222 — 2026-12-24 · Salinan 1080p kembali satu jalur</b></summary>

- Proses paralel dicabut: hampir tidak lebih cepat dan diduga membuat perekam layar berhenti.
- Persen akurat dan label "Menyelesaikan salinan" tetap ada.

</details>

<details>
<summary><b>Batch221 — 2026-12-24 · Salinan 1080p diproses paralel</b></summary>

- Video 8 detik ke atas dibagi dua dan disalin bersamaan; bila gagal, otomatis diulang satu jalur.
- Persen dihitung dari bingkai yang sudah diolah; tahap akhir tertulis "Menyelesaikan salinan".

</details>

<details>
<summary><b>Batch220 — 2026-12-24 · Perbaikan salinan 1080p gagal</b></summary>

- Salinan 1080p memakai decoder cadangan saat decoder chip menolak video.
- Membereskan temuan SpotBugs dan lint dari Gerbang Validasi run 62.

</details>

<details>
<summary><b>Batch219 — 2026-12-24 · Pesan galat pembaruan lebih jelas</b></summary>

- Saat batas cek GitHub tercapai, app menyebut jam untuk mencoba lagi.

</details>

<details>
<summary><b>Batch218 — 2026-12-24 · Salinan 1080p untuk video UHD</b></summary>

- Video di atas 1080p dapat dibuatkan salinan putar; tidak masuk galeri dan dibatasi 500 MB.

</details>

<details>
<summary><b>Batch217 — 2026-12-24 · Kecepatan pemutar</b></summary>

- Pemutar video punya pilihan kecepatan 0,25× sampai 2×.

</details>

<details>
<summary><b>Batch216 — 2026-12-24 · Thumbnail video tidak lagi hitam</b></summary>

- Thumbnail video yang gagal atau gelap kini diambil dari bagian tengah video.

</details>

<details>
<summary><b>Batch215 — 2026-12-24 · Refresh layar terukur benar</b></summary>

- Laporan log membaca refresh layar setelah mode sentuh sempat aktif.

</details>

<details>
<summary><b>Batch214 — 2026-12-24 · Layar mulus saat disentuh</b></summary>

- Refresh tertinggi diminta saat layar disentuh, lalu dilepas 3 detik setelah jari diangkat.

</details>

<details>
<summary><b>Batch213 — 2026-12-23 · Waktu tampil terbaca</b></summary>

- Waktu tampil app kini muncul di laporan log dan tab Mesin.
- Laporan menandai bila percepat muat belum selesai.

</details>

<details>
<summary><b>Batch212 — 2026-12-23 · Spesifikasi dan performa di laporan log</b></summary>

- Laporan log kini memuat data app, perangkat, memori, dan kelancaran layar.

</details>

<details>
<summary><b>Batch211 — 2026-12-23 · Percepat muat otomatis</b></summary>

- Setelah pembaruan, app dipercepat sendiri saat dibuka bila Shizuku diizinkan.

</details>

<details>
<summary><b>Batch210 — 2026-12-23 · Menu lebih ringan saat digulir</b></summary>

- Bevel kartu dan tombol berbentuk bundar digambar tanpa pemotongan jalur yang mahal.

</details>

<details>
<summary><b>Batch209 — 2026-12-23 · Tombol putar di tengah layar</b></summary>

- Putar, mundur, dan maju video pindah ke tengah layar dengan latar tembus pandang.
- Tombol tutup dan nama video tidak lagi menimpa bilah status.

</details>

<details>
<summary><b>Batch208 — 2026-12-23 · Kunci potret di pemutar video</b></summary>

- Tombol rotasi video kini berganti: otomatis, kunci lanskap, kunci potret.

</details>

<details>
<summary><b>Batch207 — 2026-12-23 · Kecerahan video dan diagnosis tersendat</b></summary>

- Membuka video tidak lagi mengubah kecerahan layar sampai digeser.
- Video yang tersendat atau gagal kini tercatat di laporan log.

</details>

<details>
<summary><b>Batch206 — 2026-12-23 · Laporan log lebih ringkas</b></summary>

- Catatan bawaan Android (gestur kembali dan sejenisnya) pindah ke saringan Sistem.
- Temuan dari versi lama dipisah dari masalah sekarang di laporan.

</details>

<details>
<summary><b>Batch205 — 2026-12-23 · Tata letak Diagnostik</b></summary>

- Diagnostik disusun ulang: tab bersegmen, satu kartu per kelompok, dan jarak yang lega.
- Tombol tidak lagi menimpa daftar saat digulir.
- Temuan SpotBugs dari coroutine dikecualikan sebagai positif palsu.

</details>

<details>
<summary><b>Batch204 — 2026-12-23 · Temuan log lebih bersih</b></summary>

- Pesan sistem yang hanya menyebut Snaply pindah ke saringan Sistem.
- Prompt buka kunci menunggu layar aktif.
- Log mentah di laporan membawa lebih sedikit baris sistem.

</details>

<details>
<summary><b>Batch203 — 2026-12-23 · Laporan log disaring</b></summary>

- Laporan yang disimpan dan dibagikan hanya berisi baris Snaply.
- Log aplikasi lain tetap bisa dilihat di saringan Sistem.

</details>

<details>
<summary><b>Batch202 — 2026-12-23 · Mesin lewat Shizuku</b></summary>

- Tab Mesin baru: percepat muat app serta ukur waktu tampil, frame tersendat, dan memori.
- Diagnostik membaca log sistem penuh bila Shizuku diizinkan.

</details>

<details>
<summary><b>Batch201 — 2026-12-23 · Koneksi Shizuku</b></summary>

- Tab Izin menampilkan status Shizuku dan bisa meminta izinnya; belum ada fitur yang memakainya.
- Temuan SpotBugs pada pemulihan posisi diperbaiki.

</details>

<details>
<summary><b>Batch200 — 2026-12-23 · Izin dan uji mandiri</b></summary>

- Diagnostik kini punya tab Izin dan Uji mandiri.
- Dua temuan SpotBugs pada pemulihan posisi diperbaiki.

</details>

<details>
<summary><b>Batch199 — 2026-12-23 · Perbaikan pemulihan layar</b></summary>

- Setelan, Sampah, dan folder terakhir kini terbuka lagi setelah app ditutup.

</details>

<details>
<summary><b>Batch198 — 2026-12-23 · Tanpa kedip Beranda dan pasang otomatis</b></summary>

- App langsung membuka layar terakhir tanpa menampilkan Beranda dulu.
- Pembaruan Snaply dipasang tanpa dialog bila Android mengizinkan; bila tidak, pemasang biasa dipakai.

</details>

<details>
<summary><b>Batch197 — 2026-12-23 · Pulihkan layar dan tab terakhir</b></summary>

- Sampah, Setelan beserta bagiannya, folder, bagian Beranda, tampilan geser/kisi, dan saringan Diagnostik dipulihkan.

</details>

<details>
<summary><b>Batch196 — 2026-12-23 · Opsi utuh dan bagian terakhir</b></summary>

- Pilihan jeda kunci dan retensi sampah kini pindah baris, tidak terpotong.
- Bagian Beranda yang terakhir dibuka dipulihkan saat app dibuka lagi.

</details>

<details>
<summary><b>Batch195 — 2026-12-23 · Jeda pengunci app</b></summary>

- Pilihan jeda kunci: Langsung, 30 detik, 1 menit, atau 5 menit, dan tersimpan.
- Bawaan tetap Langsung.

</details>

<details>
<summary><b>Batch194 — 2026-12-23 · Relief dan ornamen kartu</b></summary>

- Kartu tema Burgundy lebih timbul, bergradasi beludru, dengan bingkai emas ganda dan ornamen berlian.
- Tombol dan chip tetap polos.

</details>

<details>
<summary><b>Batch193 — 2026-12-23 · Tema Old Money Burgundy</b></summary>

- Tema baru Old Money Burgundy menjadi bawaan; pilihan tema yang tersimpan tidak diubah.
- Emas untuk Simpan, burgundy untuk Hapus; kartu berbingkai emas ganda.

</details>

<details>
<summary><b>Batch192 — 2026-12-23 · Baris folder lebih jelas</b></summary>

- Ikon pensil dan lingkaran diganti tombol "Ubah nama" dan status pemeriksaan dalam teks.
- Segarkan, acak, dan setelan hanya tampil di Beranda.

</details>

<details>
<summary><b>Batch191 — 2026-12-23 · Ubin utuh dan lebih lega</b></summary>

- Garis tepi ubin yang tampak putus setengah diperbaiki di semua permukaan relief.
- Tombol ikon berjarak, baris album lebih longgar, dan status selesai lebih jelas.

</details>

<details>
<summary><b>Batch190 — 2026-12-23 · Menu urutan relief</b></summary>

- Baris pada menu urutan di layar geser memakai relief.

</details>

<details>
<summary><b>Batch189 — 2026-12-23 · Relief di sisa komponen</b></summary>

- Dialog, tombol, tombol ikon, kolom teks, slider, indikator, radio, pil urutan, dan spanduk memakai relief.

</details>

<details>
<summary><b>Batch188 — 2026-12-23 · Dialog relief</b></summary>

- Dialog dan tombolnya di Sampah, ubah nama folder, dan target pembersihan memakai relief.
- Chip pilihan target memakai relief.

</details>

<details>
<summary><b>Batch187 — 2026-12-23 · Kontrol relief</b></summary>

- Sakelar dan chip di Pengaturan memakai relief.
- Tombol pada kartu pembaruan memakai relief.

</details>

<details>
<summary><b>Batch186 — 2026-12-23 · Tipografi relief</b></summary>

- Angka utama di Beranda dan ringkasan selesai geser tampil timbul.
- Label bagian tampil terpahat.

</details>

<details>
<summary><b>Batch185 — 2026-12-23 · Temuan CI dan progres unduhan</b></summary>

- Temuan detekt dan lint dari Batch184 diperbaiki.
- Bilah unduhan pembaruan memakai jalur cekung relief.

</details>

<details>
<summary><b>Batch184 — 2026-12-23 · Thumbnail video dan alur pahat</b></summary>

- Thumbnail video diambil dari sistem lebih dulu; dekoder bingkai lama menjadi cadangan.
- Beranda: garis pemisah menjadi alur pahat dan bilah target menjadi jalur cekung.

</details>

<details>
<summary><b>Batch183 — 2026-12-23 · Gestur kembali Android</b></summary>

- `enableOnBackInvokedCallback` diaktifkan di manifest atas izin pengguna.

</details>

<details>
<summary><b>Batch182 — 2026-12-23 · Diagnostik lebih tajam</b></summary>

- Kebisingan sistem dipisah ke saringan Sistem; temuan sebelum pemasangan ditandai Versi lama.
- Log mentah di laporan tidak lagi dipenuhi baris info tampilan.

</details>

<details>
<summary><b>Batch181 — 2026-12-23 · Diagnostik dan log</b></summary>

- Menu baru di Pengaturan: ambil potret logcat, masalah dikelompokkan dan diurutkan dengan petunjuk.
- Laporan bisa disimpan, dibagikan, atau disalin per temuan; jalur berkas disamarkan.

</details>

<details>
<summary><b>Batch180 — 2026-12-23 · Bilah atas relief</b></summary>

- Bilah atas semua layar sewarna kanvas tema, berjudul timbul dan bergaris alur.
- Tombol utama menampilkan efek tekan walau diketuk cepat.
- Deskripsi empat tema disesuaikan dengan tampilannya.

</details>

<details>
<summary><b>Batch179 — 2026-12-23 · Transisi ala iOS</b></summary>

- Pindah layar, ubin Beranda, dan menu Pengaturan memakai geser dorong dan tarik.
- Jeda efek tekan dipendekkan; Beranda tidak lagi menyusun daftar pencarian saat tidak mencari.

</details>

<details>
<summary><b>Batch178 — 2026-12-23 · Showcase tema dan efek tekan</b></summary>

- Kartu pilihan tema tampil dengan warna, siluet, dan kedalaman temanya sendiri.
- Ketukan cepat pada ubin kini menampilkan efek tekan sebelum pindah.
- Tombol bulat di layar geser dan tombol hapus memakai mesin relief.

</details>

<details>
<summary><b>Batch177 — 2026-12-23 · Identitas tiap tema</b></summary>

- Signature: biru malam, sudut bulat besar. Amber: magenta, sudut potong, bibir sian, timbul paling tebal.
- Indigo: tipis dan rapi. Sage: sudut organik, dinding terakota.

</details>

<details>
<summary><b>Batch176 — 2026-12-23 · Mesin relief 3D</b></summary>

- Semua tema memakai satu mesin relief: kartu, tombol, chip info, dan kanvas latar.
- Kartu dan tombol yang ditekan berubah cekung; tepi tajam tanpa blur.

</details>

<details>
<summary><b>Batch175 — 2026-12-23 · Peringatan CI dibersihkan</b></summary>

- Semua GitHub Actions dinaikkan ke versi berbasis Node 24 di Build APK dan Gerbang Validasi.
- Peringatan `setup-java@v4` usang ditangani dengan `@v5`.

</details>

<details>
<summary><b>Batch174 — 2026-12-23 · Laporan crash berlabel</b></summary>

- Nama berkas dan kepala laporan crash memuat Snaply, batch, jenis galat, dan titik kode.
- Stack trace APK rilis kini memakai nama kelas asli.

</details>

<details>
<summary><b>Batch173 — 2026-12-23 · Kartu pembaruan</b></summary>

- Unduh pembaruan jadi satu kartu di Tentang: status, ringkasan, progres, dan satu tombol utama.
- Dialog pembaruan dihapus; tombol kembali ditahan selama mengunduh.

</details>

<details>
<summary><b>Batch172 — 2026-12-23 · Beranda jadi ringkasan dan ubin</b></summary>

- Beranda menampilkan ringkasan penyimpanan dan tiga ubin: Bersihkan cepat, Deteksi pintar, Semua foto.
- Tiap ubin membuka layar sendiri; posisi terakhir diingat saat kembali dari layar geser.

</details>

<details>
<summary><b>Batch171 — 2026-12-23 · Penyimpanan Pengaturan lewat ViewModel</b></summary>

- Semua perubahan Pengaturan kini disimpan lewat `SettingsViewModel`.

</details>

<details>
<summary><b>Batch170 — 2026-12-23 · Pengaturan memakai ViewModel</b></summary>

- Nilai Pengaturan kini dibaca lewat satu keadaan di `SettingsViewModel`; tampilan tidak berubah.

</details>

<details>
<summary><b>Batch169 — 2026-12-23 · Tombol kecil lebih mudah ditekan</b></summary>

- Tombol tutup pratinjau dan tombol perbesar di kisi kini berarea sentuh 48dp.

</details>

<details>
<summary><b>Batch168 — 2026-12-23 · Migrasi siklus hidup selesai</b></summary>

- Pratinjau video dan tombol berhenti membaca data saat aplikasi di latar belakang.

</details>

<details>
<summary><b>Batch167 — 2026-12-23 · Layar utama dan geser sadar siklus hidup</b></summary>

- Layar utama dan layar geser berhenti membaca data saat aplikasi di latar belakang.

</details>

<details>
<summary><b>Batch166 — 2026-12-23 · Pengaturan sadar siklus hidup</b></summary>

- Pengaturan berhenti membaca data saat aplikasi di latar belakang.
- Satu peringatan kompilator (nama bertumpuk) di Pengaturan dibereskan.

</details>

<details>
<summary><b>Batch165 — 2026-12-23 · Ubin Pengaturan dirapikan</b></summary>

- Kartu Neumorph kini mengisi penuh lebar dan tingginya, tidak lagi selebar teks.
- Ubin Pengaturan seragam dan berikon; ubin ganjil terakhir selebar layar.

</details>

<details>
<summary><b>Batch164 — 2026-12-23 · Pengaturan jadi menu ubin</b></summary>

- Daftar panjang Pengaturan diganti 11 ubin; tiap bagian dibuka di layar sendiri.

</details>

<details>
<summary><b>Batch163 — 2026-12-23 · Build APK jadi satu job</b></summary>

- Catatan rilis dan penerbitan digabung ke job Bangun APK, tanpa artifact antara.

</details>

<details>
<summary><b>Batch162 — 2026-12-23 · R8 tidak lagi memproses seluruh ikon</b></summary>

- Aturan R8 hanya mempertahankan ikon Filled yang dipakai, bukan seluruh paket `material-icons-extended`.

</details>

<details>
<summary><b>Batch161 — 2026-12-23 · Sisa temuan SpotBugs dan build lebih cepat</b></summary>

- Hasil `delete`/`mkdirs` kini diperiksa; positif palsu `NP_*` disaring per kelas.
- Build APK menyimpan cache di `main`, tidak memasang ulang Android SDK, dan mengambil riwayat dangkal.

</details>

<details>
<summary><b>Batch160 — 2026-12-23 · Tampilan run GitHub Actions diringkas</b></summary>

- Ringkasan Gradle di Build APK, tabel lini masa, dan anotasi ringkasan validasi dihapus.

</details>

<details>
<summary><b>Batch159 — 2026-12-23 · Noise SpotBugs, durasi build, label laporan</b></summary>

- SpotBugs menyaring pola bytecode Kotlin/Compose lewat `config/spotbugs/exclude.xml`.
- Build APK melewati lintVital dan boleh memakai cache build.
- Artifact laporan Gerbang Validasi bernama `SNP_run<N>_Batch<B>`.

</details>

<details>
<summary><b>Batch158 — 2026-12-23 · Temuan validasi tahap 2</b></summary>

- detekt `InstanceOfCheckForException`: `catch` di `HashCacheStore.kt` dan `UpdateChecker.kt` dipecah, `CancellationException` tetap diteruskan.

</details>

<details>
<summary><b>Batch157 — 2026-12-23 · Temuan validasi tahap 1</b></summary>

- detekt `InstanceOfCheckForException`: tiga `catch` di `MainActivity.kt` dipecah jadi `CancellationException` lalu `Exception`.
- SpotBugs `STCAL`: `CrashLogger.kt` membuat `SimpleDateFormat` per panggilan, bukan bersama.

</details>

<details>
<summary><b>Batch156 — 2026-12-23 · Ringkasan run Gerbang Validasi diringkas</b></summary>

- Ringkasan Gradle bawaan `setup-gradle` dimatikan di tujuh job `analisis`; yang tersisa hanya ringkasan `laporan (gabung)`.
- Tabel lini masa dipersingkat: dua langkah terlama per job dengan nama pendek.

</details>

<details>
<summary><b>Batch155 — 2026-12-23 · Mirror Maven Central</b></summary>

- Mirror Google untuk Maven Central didahulukan di kedua `settings.gradle.kts`, karena run 273 dan 274 gagal saat mengunduh dependensi.

</details>

<details>
<summary><b>Batch154 — 2026-12-23 · Perbaikan temuan validasi dan ringkasan baru</b></summary>

- detekt: pengecualian dicatat ke log; tangkapan luas yang disengaja diberi `@Suppress`; `!!` dan cast tidak aman dihapus.
- Kode mati sebelum API 31 dihapus; peringatan Kotlin dibereskan.
- SpotBugs (`-textui`) dan ArchUnit (`fileClasspath`) diperbaiki; uji unit pertama ditambahkan.
- Ringkasan run baru: status 7 alat dan tabel lini masa.

</details>

<details>
<summary><b>Batch153 — 2026-12-23 · Label artifact seragam</b></summary>

- Semua artifact workflow berlabel `SNP_<jenis>_run_<N>_batch_<B>`, termasuk berkas APK dan laporan.

</details>

<details>
<summary><b>Batch152 — 2026-12-23 · Dua workflow paralel</b></summary>

- Build APK kini khusus membangun dan menerbitkan; APK dan catatan rilis disiapkan paralel.
- Gerbang validasi baru: lint, detekt, SpotBugs, ArchUnit, uji unit, dan assembleDebug menghasilkan satu `laporan-untuk-claude.txt`.
- Tidak ada perubahan pada aplikasi.

</details>

<details>
<summary><b>Batch151 — 2026-12-23 · Perapian repositori</b></summary>

- README baru dengan tabel pintasan dan bagian yang dapat diciutkan.
- Dokumentasi aktif berbahasa Indonesia, dipusatkan di `docs/`; catatan lama dipindahkan ke `docs/arsip/`.
- Catatan rilis dan ringkasan CI dibuat ringkas; rinciannya dapat diciutkan.
- Tidak ada perubahan pada fitur aplikasi.

</details>

<details>
<summary><b>Batch150 — 2026-10-05 · Perbaikan temuan analisis statis</b></summary>

- Menutup temuan lint pada panel neumorphism dan pemutar video, serta satu temuan detekt. Tanpa perubahan fitur.

</details>

<details>
<summary><b>Batch148–149 — 2026-10-05 · Bahasa baku dan analisis statis</b></summary>

- Seluruh teks aplikasi memakai bahasa Indonesia baku.
- detekt dan lintDebug berjalan di CI tanpa memblokir rilis; laporannya diberi penanda Snaply.

</details>

<details>
<summary><b>Batch144–147 — Pengalaman membersihkan</b></summary>

- Kelola folder tujuan pindah (sematkan atau sembunyikan).
- Dua jenis pengingat terpisah.
- Tampilan layar bersih-bersih dapat diatur.
- Tawaran memeriksa ulang folder yang sudah selesai.

</details>
