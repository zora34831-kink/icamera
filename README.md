# ICAMERA

Aplikasi kamera Android yang dikembangkan oleh **Zora Dev**.

## Fitur saat ini
- Pratinjau kamera langsung menggunakan CameraX.
- Mengambil foto dan menyimpan ke galeri perangkat.
- Merekam video dan menyimpan ke galeri.
- Beralih kamera depan dan belakang.
- Lampu kilat perangkat (jika tersedia).
- Pilihan pembesaran 1x, 2x, dan 3x (bergantung kemampuan kamera).
- Halaman informasi aplikasi dan pemeriksaan pembaruan melalui JSON daring.

## Pemeriksaan pembaruan
Manifest:
`https://raw.githubusercontent.com/zora34831-kink/icamera/main/version.json`

Untuk menerbitkan versi baru:
1. Naikkan `versionCode` dan `versionName` pada `app/build.gradle.kts`.
2. Bangun APK rilis dan tandatangani dengan kunci yang sama seperti versi sebelumnya.
3. Buat GitHub Release dan unggah aset dengan nama persis `ICAMERA.apk`.
4. Perbarui `version.json` dengan nomor versi, catatan, ukuran, dan tautan APK.
5. Pastikan tautan unduhan pada manifest benar-benar tersedia.

APK pembaruan harus memakai applicationId dan sertifikat penandatanganan yang sama agar Android dapat memasangnya sebagai pembaruan. Pengguna tetap menyetujui pemasangan melalui Android.

## Build di AndroidIDE
1. Buka repositori ini sebagai proyek Gradle.
2. Gunakan JDK 17 dan tunggu sinkronisasi.
3. Jalankan tugas `assembleDebug`.
4. APK uji akan berada di `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions juga menjalankan build otomatis setiap ada perubahan pada cabang utama.

## Batasan yang diketahui
- Efek Liquid Glass dari pustaka Kyant0 belum diintegrasikan.
- Mode potret, panorama, dan sinematik belum tersedia; aplikasi saat ini menyediakan foto dan video dasar melalui CameraX.
- Tombol zoom merupakan pilihan tingkat pembesaran perangkat lunak; tidak menjamin lensa optik 0,5x/2x/3x.
- Kualitas foto/video, lampu kilat, dan kamera depan bergantung pada dukungan perangkat.
- APK belum diterbitkan sebagai GitHub Release. Tautan unduhan akan aktif setelah aset `ICAMERA.apk` diunggah.

## Pengembang
**ZORA DEV**

ICAMERA © 2026
