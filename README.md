# AppShield

**AppShield** adalah aplikasi Android native (**Kotlin + Jetpack Compose + Material 3**) untuk memblokir aplikasi pilihan agar hanya dapat dibuka dengan **password teks (huruf & angka)**, dilengkapi proteksi **anti-uninstall** berlapis menggunakan **Device Administrator** dan **Settings/Installer Guard**.

## Fitur Utama

- **Pemblokiran Aplikasi Real-Time**: Menggunakan `AccessibilityService` (`TYPE_WINDOW_STATE_CHANGED` & `TYPE_WINDOW_CONTENT_CHANGED`) untuk mendeteksi aplikasi yang dibuka dan menampilkan layar kunci penuh (`LockScreenActivity`).
- **Kunci Password Teks Aman**:
  - Minimal 6 karakter, wajib kombinasi huruf dan angka.
  - Disimpan dalam bentuk hash **`PBKDF2WithHmacSHA256`** (120.000 iterasi) dengan salt acak 16-byte (tidak pernah menyimpan plain text).
  - Verifikasi constant-time (`MessageDigest.isEqual`).
  - Proteksi *brute-force*: jeda waktu (*cooldown*) **30 detik** setelah 5 kali salah memasukkan password berturut-turut.
- **Proteksi Anti-Uninstall (2 Lapis)**:
  - **Device Administrator (`BlockerDeviceAdminReceiver`)**: Mencegah tombol uninstall menghapus aplikasi secara langsung.
  - **Settings & Installer Guard**: Mengunci halaman sensitif seperti *App Info*, *Device Admin*, *Accessibility Settings*, dan dialog *Uninstall / Force Stop* dengan password. Tersedia juga **Strict Mode** untuk mengunci seluruh menu Pengaturan.
- **Aturan Kunci Ulang (*Relock Policy*)**:
  - *Saat layar mati* (`ON_SCREEN_OFF`)
  - *Langsung saat keluar aplikasi* (`IMMEDIATE`)
  - *Setelah 5 menit* (`AFTER_5_MINUTES`)
- **Gerbang Autentikasi Internal**: Pengaturan dan daftar blokir di dalam AppShield juga dikunci dengan password utama.

## Tech Stack

- **Bahasa**: Kotlin (`2.2.10`)
- **UI**: Jetpack Compose + Material 3 (Compose BOM `2026.02.01`)
- **Build System**: Gradle `9.3.1` + Android Gradle Plugin `9.1.0`
- **SDK**: `minSdk 26` (Android 8.0+), `targetSdk 35`, `compileSdk 36`
- **Testing**: JUnit `4.13.2`

## Cara Build & Menjalankan Unit Test

Pastikan **JDK 17+** dan **Android SDK** (`platform android-36`) sudah terpasang, lalu jalankan dari root proyek:

```bash
# Menjalankan unit test
./gradlew testDebugUnitTest

# Membangun APK debug
./gradlew assembleDebug
```

Di Windows PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

Output APK debug berada di `app/build/outputs/apk/debug/app-debug.apk`.

## Pengaturan Izin di Perangkat Android

Setelah memasang APK:
1. Buat password teks utama saat aplikasi pertama kali dibuka.
2. Di tab **Beranda**, aktifkan 3 izin wajib:
   - **Accessibility Service** — mendeteksi aplikasi target dan halaman sensitif Pengaturan.
   - **Tampil di Atas Aplikasi Lain (Overlay)** — memastikan layar kunci muncul dengan cepat.
   - **Device Administrator** — mencegah penghapusan langsung aplikasi.
3. Buka tab **Aplikasi**, lalu aktifkan toggle pada aplikasi yang ingin dikunci.

## Catatan Keamanan Android

Kombinasi **Device Administrator** dan **Settings Guard** efektif mencegah penghapusan AppShield dari penggunaan sehari-hari. Secara desain OS Android (non-root / non-Device-Owner), jalur darurat sistem seperti *Safe Mode*, *Factory Reset*, atau perintah `adb` tetap tersedia agar perangkat tidak terkunci permanen bila pengguna lupa password.

## Struktur Proyek

```text
app/src/
├── main/
│   ├── AndroidManifest.xml
│   ├── res/
│   │   ├── drawable/
│   │   ├── mipmap-anydpi-v26/
│   │   ├── values/
│   │   └── xml/
│   └── java/com/appblocker/shield/
│       ├── MainActivity.kt
│       ├── data/
│       │   ├── AppContainer.kt
│       │   ├── InstalledAppsRepository.kt
│       │   ├── PasswordManager.kt
│       │   ├── PreferencesRepository.kt
│       │   └── UnlockSessionManager.kt
│       ├── service/
│       │   ├── AppBlockerAccessibilityService.kt
│       │   ├── BlockerDeviceAdminReceiver.kt
│       │   ├── BootReceiver.kt
│       │   ├── PermissionStatusHelper.kt
│       │   └── ScreenOffReceiver.kt
│       └── ui/
│           ├── applist/AppListScreen.kt
│           ├── auth/AppAuthScreen.kt
│           ├── components/
│           ├── dashboard/DashboardScreen.kt
│           ├── lockscreen/LockScreenActivity.kt
│           ├── settings/SettingsScreen.kt
│           ├── setup/SetupPasswordScreen.kt
│           └── theme/Theme.kt
└── test/java/com/appblocker/shield/
    ├── PasswordManagerTest.kt
    └── UnlockSessionManagerTest.kt
```
