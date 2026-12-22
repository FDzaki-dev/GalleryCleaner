<div align="center">

# Snaply

**Bersihkan galeri cukup dengan geser.** Geser kiri untuk menghapus, geser kanan untuk menyimpan.

[![Build APK](https://github.com/FDzaki-dev/GalleryCleaner/actions/workflows/build.yml/badge.svg)](https://github.com/FDzaki-dev/GalleryCleaner/actions/workflows/build.yml)
[![Rilis terbaru](https://img.shields.io/github/v/release/FDzaki-dev/GalleryCleaner?label=rilis%20terbaru)](https://github.com/FDzaki-dev/GalleryCleaner/releases/latest)
![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84)

### [⬇️ Unduh APK terbaru](https://github.com/FDzaki-dev/GalleryCleaner/releases/latest)

</div>

## Pintasan

| Aplikasi | Pengembangan | Dokumentasi |
|---|---|---|
| [Unduh APK](https://github.com/FDzaki-dev/GalleryCleaner/releases/latest) | [Status build](https://github.com/FDzaki-dev/GalleryCleaner/actions/workflows/build.yml) | [Pusat dokumentasi](docs/README.md) |
| [Semua rilis](https://github.com/FDzaki-dev/GalleryCleaner/releases) | [Gerbang validasi](https://github.com/FDzaki-dev/GalleryCleaner/actions/workflows/android-artifact.yml) | [Riwayat perubahan](CHANGELOG.md) |
| [Laporkan masalah](https://github.com/FDzaki-dev/GalleryCleaner/issues/new) | [Riwayat commit](https://github.com/FDzaki-dev/GalleryCleaner/commits/main) | [Status proyek](PROJECT_STATE.md) |
| [Daftar masalah](https://github.com/FDzaki-dev/GalleryCleaner/issues) | [Secrets penandatanganan](https://github.com/FDzaki-dev/GalleryCleaner/settings/secrets/actions) | [Peta jalan](docs/PETA_JALAN.md) |

> Klik judul bertanda ▸ untuk membuka atau menciutkan bagiannya.

<details>
<summary><b>Fitur</b></summary>

- Memuat seluruh foto dan video perangkat melalui `MediaStore`.
- Pengelompokan per bulan atau album; urutan menurut tanggal, ukuran, atau nama.
- Kartu geser: hapus, simpan, atau pindahkan ke folder.
- Mode bersih acak, target pembersihan, dan lanjutan progres per kelompok.
- Deteksi foto mirip dan foto buram langsung di perangkat, tanpa unggahan.
- Cadangan opsional sebelum menghapus permanen, serta layar Sampah.
- Kunci aplikasi (biometrik atau PIN), pilihan tema, pencatat crash, dan pembaruan dalam aplikasi.

</details>

<details>
<summary><b>Membangun APK</b></summary>

APK dibangun otomatis oleh GitHub Actions pada setiap push ke `main`; tidak perlu kompilasi lokal. Langkah lengkap: [Panduan build](docs/PANDUAN_BUILD.md).

</details>

<details>
<summary><b>Struktur repositori</b></summary>

```
.
├── app/                    Kode aplikasi (Kotlin, Jetpack Compose)
├── config/detekt/          Aturan detekt
├── tools/static-analysis/  Build terpisah untuk detekt
├── docs/                   Panduan dan peta jalan
│   └── arsip/              Catatan lama (tidak diperbarui)
├── .github/                Workflow build, gerbang validasi, dan skripnya
├── CHANGELOG.md            Riwayat perubahan
└── PROJECT_STATE.md        Status dan titik lanjut pekerjaan
```

</details>

<div align="right"><a href="#snaply">⬆️ Kembali ke atas</a></div>
