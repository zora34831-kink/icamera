# ICAMERA

Aplikasi Android ICAMERA oleh **Zora Dev**.

## Pemeriksaan pembaruan

Aplikasi membaca manifest JSON dari:

`https://raw.githubusercontent.com/zora34831-kink/icamera/main/version.json`

Manifest memuat:
- `versionName`: nama versi yang ditampilkan.
- `versionCode`: angka pembanding versi; harus selalu meningkat.
- `changelog`: daftar perubahan.
- `apkUrl`: tautan unduhan langsung APK.
- `apkSize`: keterangan ukuran APK.
- `forceUpdate`: penanda pembaruan wajib (ditampilkan sebagai pemberitahuan).

## Menerbitkan pembaruan

1. Naikkan `versionCode` dan `versionName` pada `app/build.gradle.kts`.
2. Bangun APK rilis dan tandatangani dengan kunci yang sama seperti versi sebelumnya.
3. Buat GitHub Release dengan tag, misalnya `v1.0.1`.
4. Unggah APK dengan nama persis `ICAMERA.apk`.
5. Perbarui `version.json` pada cabang `main`: isi versi, catatan perubahan, ukuran, dan tautan langsung APK.
6. Pastikan aset APK tersedia pada tautan `https://github.com/zora34831-kink/icamera/releases/latest/download/ICAMERA.apk`.

**Status saat ini:** kerangka Android dan pemeriksa pembaruan telah ditambahkan. APK belum diterbitkan, jadi tautan unduhan belum aktif sampai rilis pertama dengan aset `ICAMERA.apk` dibuat.

## Struktur aplikasi

- `app/src/main/java/com/icamera/app/MainActivity.kt`: halaman Tentang dan pemeriksaan pembaruan.
- `app/src/main/AndroidManifest.xml`: izin internet dan aktivitas utama.
- `app/build.gradle.kts`: konfigurasi aplikasi Android.
- `version.json`: manifest versi daring.

## Build di AndroidIDE

Buka repositori sebagai proyek Gradle di AndroidIDE, tunggu sinkronisasi, lalu jalankan `assembleDebug` untuk menguji aplikasi. Untuk distribusi, buat APK rilis yang ditandatangani.

Catatan: proyek yang tersedia di repositori ini merupakan kerangka fitur informasi dan pembaruan. Kode kamera dan integrasi Liquid Glass belum disertakan.

## Pengembang

**ZORA DEV**

ICAMERA © 2026
