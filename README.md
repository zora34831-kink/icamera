# iCAMERA 2.0.0
Aplikasi kamera Android milik **Zora Dev**. Proyek baru menggunakan **Java + XML**, CameraX, dan antarmuka gelap bergaya Liquid Glass.

## Fitur aktif
- Pratinjau kamera langsung.
- Foto JPEG kualitas 95.
- Watermark pada foto: model perangkat, tulisan iCAMERA, tanggal dan waktu.
- Video HD dengan audio.
- Kamera depan/belakang, lampu kilat, dan zoom digital sesuai kemampuan perangkat.
- Mode Pro dengan kompensasi eksposur.
- Penyimpanan foto/video di DCIM/iCAMERA.
- Identitas aplikasi dipertahankan: com.icamera.app.

## Catatan fitur
Panel Liquid Glass menggunakan lapisan transparan dan garis kaca; efek blur/lens penuh berbeda menurut versi Android dan perangkat. Watermark saat ini menampilkan model perangkat serta tanggal/waktu aktual; tidak mengarang nilai shutter/ISO/fokus. Mode LUT belum aktif dan tombol WARNA memberi pemberitahuan. AI Depth, MiDaS/Depth Anything, Live Photo, dan stabilisasi vendor belum diintegrasikan pada build ini.

## Build AndroidIDE
- Buka folder repository sebagai proyek Gradle.
- Gunakan JDK 17, Android SDK Platform 35, Gradle 8.13, dan Android Gradle Plugin 8.13.2.
- Sinkronkan Gradle, lalu jalankan `:app:assembleDebug`.
- APK: `app/build/outputs/apk/debug/app-debug.apk`.
- Berikan izin kamera dan mikrofon saat pertama kali dibuka.

## Identitas
- Nama: iCAMERA
- Pengembang: Zora Dev
- Application ID: com.icamera.app
- Versi: 2.0.0
