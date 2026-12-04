# iCAMERA

Aplikasi kamera Android dari **Zora Dev**. Dibangun dengan Java, XML, dan CameraX.

## Fitur yang tersedia
- Pratinjau kamera belakang/depan.
- Foto JPEG kualitas tinggi dan video HD dengan audio.
- Flash/torch, zoom 1×/2×/3×.
- Mode Pro: kompensasi eksposur, tap-to-focus, pilihan white balance.
- ISO, kecepatan rana, dan fokus manual jika perangkat melaporkan dukungan Camera2 yang sesuai.
- Impor LUT 3D berformat .cube dan penerapan LUT pada foto.
- Watermark iCAMERA pada foto yang disimpan.
- Simpan foto/video ke DCIM/iCAMERA.

## Build di AndroidIDE
1. Unduh/clone repositori ini.
2. Buka folder proyek (folder yang berisi `settings.gradle`) di AndroidIDE.
3. Tunggu Gradle menyelesaikan sinkronisasi.
4. Jalankan tugas `app > Tasks > build > assembleDebug`.
5. APK debug berada di `app/build/outputs/apk/debug/app-debug.apk`.

Konfigurasi: Android Gradle Plugin 8.13.2, Java 17, compileSdk 35, minSdk 23.

## Catatan perangkat
Kontrol manual bergantung pada kemampuan sensor kamera. Sebagian ponsel tidak menyediakan ISO/rana manual atau fokus manual. iCAMERA menonaktifkan kontrol yang tidak didukung. LUT saat ini diterapkan ke hasil foto, bukan preview langsung. Efek depth/cinematic dan stabilisasi khusus belum termasuk dalam rilis ini.

## Status
Versi source 2.1.0. Jalankan build dan uji pada perangkat Android nyata sebelum distribusi. Build berhasil di CI akan menerbitkan APK debug sebagai artifact.
