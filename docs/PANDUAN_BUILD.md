# Panduan Build

[⬅️ Beranda](../README.md) · [Dokumentasi](README.md)

Setiap push ke `main` menjalankan [Build APK](https://github.com/FDzaki-dev/GalleryCleaner/actions/workflows/build.yml) dan menerbitkan APK bertanda tangan di [Rilis](https://github.com/FDzaki-dev/GalleryCleaner/releases/latest). Siapkan dulu [secrets penandatanganan](PENANDATANGANAN_RILIS.md).

<details>
<summary><b>Ponsel Android (Termux)</b></summary>

1. Pasang Termux, lalu jalankan `pkg install git unzip -y` dan `termux-setup-storage`.
2. Ekstrak ZIP proyek, lalu masuk ke foldernya.
3. Jalankan:
   ```bash
   git init && git branch -M main && git add -A && git commit -m "Commit awal"
   git remote add origin https://github.com/<nama-pengguna>/GalleryCleaner.git
   git push -u origin main
   ```
4. Saat diminta kata sandi, gunakan Personal Access Token GitHub dengan cakupan `repo`.
5. Pantau tab **Actions**; hasilnya muncul di **Releases**.

</details>

<details>
<summary><b>Komputer (Android Studio)</b></summary>

1. Buka folder proyek di Android Studio dan tunggu sinkronisasi selesai.
2. Pilih **Build → Build APK(s)**.
3. APK debug tersedia di `app/build/outputs/apk/debug/`.

Konfigurasi rilis mengharuskan variabel penandatanganan terisi, termasuk saat sinkronisasi. Lihat [Penandatanganan rilis](PENANDATANGANAN_RILIS.md).

</details>
