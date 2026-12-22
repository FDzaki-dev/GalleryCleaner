# Penandatanganan Rilis

[⬅️ Beranda](../README.md) · [Dokumentasi](README.md) · [Buka pengaturan Secrets](https://github.com/FDzaki-dev/GalleryCleaner/settings/secrets/actions)

GitHub Actions membutuhkan empat secrets berikut:

| Secret | Isi |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | Berkas keystore dalam bentuk base64 |
| `RELEASE_KEYSTORE_PASSWORD` | Kata sandi keystore |
| `RELEASE_KEY_ALIAS` | Alias kunci |
| `RELEASE_KEY_PASSWORD` | Kata sandi kunci |

Build rilis sengaja digagalkan bila keystore permanen tidak tersedia, agar APK tidak tertandatangani dengan sertifikat lain.

> **Penting:** keystore tidak disimpan di repositori. Simpan cadangannya dengan aman; tanpa keystore yang sama, pembaruan tidak dapat dipasang di atas versi lama.
