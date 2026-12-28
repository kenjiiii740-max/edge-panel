<img src="docs/icon.svg" width="96">

# Edge Panel

[![Build APK](https://github.com/constreii/edge-panel/actions/workflows/build.yml/badge.svg)](https://github.com/constreii/edge-panel/actions/workflows/build.yml)

Panel tepi untuk Android. Geser dari sisi kanan layar, pilih aplikasi, dan aplikasi itu terbuka dalam jendela mengambang lewat Shizuku.

## Fitur

- Pegangan tipis di tepi kanan, dibuka dengan geser atau ketuk
- Daftar aplikasi favorit yang bisa dipilih sendiri
- Membuka aplikasi dalam mode freeform (pop-up)
- Kalau Shizuku belum siap, aplikasi dibuka layar penuh

## Kebutuhan

- Android 8.0 ke atas
- [Shizuku](https://shizuku.rikka.app/) untuk jendela mengambang
- Perangkat yang mendukung mode freeform (hasil bisa berbeda tiap merek)

## Pemasangan

1. Unduh APK dari halaman [Releases](https://github.com/constreii/edge-panel/releases).
2. Jalankan Shizuku.
3. Buka Edge Panel, izinkan tampil di atas aplikasi lain dan Shizuku.
4. Tekan **Aktifkan** pada Mode jendela, lalu restart HP dan jalankan Shizuku lagi.
5. Pilih aplikasi, lalu nyalakan Panel tepi.

Tombol **Aktifkan** mengubah setelan global `enable_freeform_support` dan `force_resizable_activities`. Keduanya bisa dimatikan lagi di Opsi developer.

## Build

Setiap push di-build otomatis oleh GitHub Actions. Untuk build sendiri, pakai JDK 17 dan Gradle 8.9:

```bash
gradle assembleDebug
```

## Struktur

| File | Isi |
| --- | --- |
| `EdgeService.kt` | Foreground service dan window overlay |
| `EdgeContent.kt` | Tampilan pegangan dan panel |
| `Apps.kt` | Daftar aplikasi dan perintah Shizuku |
| `MainActivity.kt` | Halaman pengaturan |

## Lisensi

[MIT](LICENSE)
