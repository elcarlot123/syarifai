# Panduan Arsitektur & Standar Kode - ELMUSIK

## 1. Spesifikasi Inti Aplikasi
- **Nama Aplikasi:** ELMUSIK
- **Package Name:** `com.elmusik.player`
- **Tipe:** Aplikasi Pemutar Musik Offline Native Android (100% Tanpa Internet)
- **Tech Stack:** Kotlin, Jetpack Compose, Material 3 Expressive, AndroidX Media3 (ExoPlayer), Room Database, Coroutines/Flow.

## 2. Aturan Aset Visual Wajib
- **Logo Utama:** `app/src/main/res/drawable/ic_logo_elmusik.png` (diolah dari master 1024x1024 px 72 DPI).
- **Background Beranda:** `app/src/main/res/drawable-xxhdpi/bg_home_elmusik.png` (ukuran 1080x2400 px, rasio 9:20, 480 DPI).
- Gunakan `ContentScale.Crop` pada `HomeBackgroundLayer.kt` beserta lapisan gradasi transparan agar teks Material 3 tetap terbaca jelas di atas background `bg_home_elmusik.png`.

## 3. Aturan Struktur & Pemisahan File
- Dilarang menggabungkan UI (`*Screen.kt`), logika (`*ViewModel.kt`), dan state (`*UiState.kt`) dalam satu file.
- Semua penamaan file Kotlin wajib `PascalCase.kt`.
- Semua penamaan resource di folder `res/` wajib `snake_case`.
- Jangan pernah menambahkan library jaringan/internet (seperti Retrofit atau OkHttp) karena ELMUSIK adalah aplikasi murni offline.
