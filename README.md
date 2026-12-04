# ICAMERA

Aplikasi kamera Android oleh **ZORA DEV**.

## Informasi pembaruan

Manifest pembaruan daring:
`https://raw.githubusercontent.com/zora34831-kink/icamera/main/version.json`

Halaman rilis:
`https://github.com/zora34831-kink/icamera/releases`

## Menerbitkan versi baru

1. Bangun APK rilis dan tandatangani dengan kunci penandatanganan yang sama dengan versi sebelumnya.
2. Naikkan `versionCode` dan `versionName` pada konfigurasi Android.
3. Buat GitHub Release dengan tag, misalnya `v1.0.1`.
4. Unggah APK sebagai aset rilis dengan nama yang konsisten, misalnya `ICAMERA.apk`.
5. Perbarui `version.json` pada cabang `main`: isi versi, catatan perubahan, tautan unduh langsung, ukuran APK, dan status pembaruan wajib.
6. Pastikan tautan APK dapat diakses publik sebelum mengumumkan pembaruan.

## Format manifest

```json
{
  "versionName": "1.0.0",
  "versionCode": 1,
  "changelog": [
    "Rilis awal ICAMERA."
  ],
  "apkUrl": "https://github.com/zora34831-kink/icamera/releases/latest",
  "apkSize": "Belum tersedia",
  "forceUpdate": false
}
```

**Penting:** Manifest awal sudah diterbitkan, tetapi repositori ini belum berisi proyek Android maupun berkas APK rilis. Tautan saat ini mengarah ke halaman rilis GitHub. Ganti `apkUrl` dengan tautan aset APK langsung setelah APK pertama diterbitkan.

## Pengembang

**ZORA DEV**

ICAMERA © 2026
