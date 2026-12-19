# AppShield

**AppShield** adalah aplikasi Android native (**Kotlin + Jetpack Compose + Material 3**) untuk memblokir aplikasi pilihan agar hanya dapat dibuka dengan **password teks (huruf & angka)**, dilengkapi proteksi **anti-uninstall** berlapis menggunakan **Device Administrator** dan **Settings/Installer Guard**, serta **pembaruan otomatis dari dalam aplikasi (In-App Auto-Updater)** melalui **GitHub Releases**.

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
- **In-App Auto-Updater (GitHub Releases)**:
  - Mengecek pembaruan otomatis saat aplikasi dibuka (setelah verifikasi password) dan tersedia tombol manual **Cek Update** di menu **Pengaturan**.
  - Mengunduh APK terbaru dengan indikator progres lalu membuka installer Android untuk menimpa versi lama **tanpa menghapus data maupun password**.
  - Ditandatangani dengan **Release Keystore permanen** sehingga semua update di masa depan selalu kompatibel.
- **Aturan Kunci Ulang (*Relock Policy*)**:
  - *Saat layar mati* (`ON_SCREEN_OFF`)
  - *Langsung saat keluar aplikasi* (`IMMEDIATE`)
  - *Setelah 5 menit* (`AFTER_5_MINUTES`)
- **Gerbang Autentikasi Internal**: Pengaturan dan daftar blokir di dalam AppShield juga dikunci dengan password utama.

## Tech Stack

- **Bahasa**: Kotlin (`2.2.10`)
- **UI**: Jetpack Compose + Material 3 (Compose BOM `2026.02.01`)
- **Build System**: Gradle `9.3.1` + Android Gradle Plugin `9.1.0`
- **CI/CD**: GitHub Actions (`.github/workflows/release.yml`)
- **SDK**: `minSdk 26` (Android 8.0+), `targetSdk 35`, `compileSdk 36`
- **Testing**: JUnit `4.13.2`

## Cara Merilis Update Baru (Otomatis)

Setiap kali ada perubahan kode dan Anda ingin aplikasi di HP menampilkan tombol **Perbarui**:

1. Naikkan `versionCode` dan `versionName` di `app/build.gradle.kts` (mis. `versionCode = 3`, `versionName = "1.2.0"`).
2. Commit & push ke branch `main`:
   ```bash
   git add .
   git commit -m "Release v1.2.0"
   git push origin main
   ```
3. Buat dan push tag versi:
   ```bash
   git tag v1.2.0
   git push origin v1.2.0
   ```

GitHub Actions akan otomatis menjalankan unit test, membangun APK release bertanda tangan permanen, dan mempublikasikannya ke **GitHub Releases**. Setelah itu, aplikasi AppShield di HP otomatis mendeteksi versi baru saat dibuka.

> **Penting:** File `appshield-release.jks` dan `keystore.properties` sengaja dikecualikan dari git (`.gitignore`) demi keamanan. Simpan cadangan file keystore tersebut di tempat aman — jangan sampai hilang karena diperlukan agar update berikutnya tetap dapat menimpa aplikasi lama.

## Cara Build & Menjalankan Unit Test Secara Lokal

```bash
# Menjalankan unit test
./gradlew testDebugUnitTest

# Membangun APK debug
./gradlew assembleDebug

# Membangun APK release (menggunakan keystore.properties lokal)
./gradlew assembleRelease
```

Di Windows PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease
```

## Pengaturan Izin di Perangkat Android

Setelah memasang APK:
1. Buat password teks utama saat aplikasi pertama kali dibuka.
2. Di tab **Beranda**, aktifkan 3 izin wajib:
   - **Accessibility Service** — mendeteksi aplikasi target dan halaman sensitif Pengaturan.
   - **Tampil di Atas Aplikasi Lain (Overlay)** — memastikan layar kunci muncul dengan cepat.
   - **Device Administrator** — mencegah penghapusan langsung aplikasi.
3. Buka tab **Aplikasi**, lalu aktifkan toggle pada aplikasi yang ingin dikunci.
4. Saat melakukan **update pertama kali dari dalam aplikasi**, Android akan meminta izin **"Pasang aplikasi tidak dikenal"** khusus untuk AppShield.

## Catatan Keamanan Android

Kombinasi **Device Administrator** dan **Settings Guard** efektif mencegah penghapusan AppShield dari penggunaan sehari-hari. Secara desain OS Android (non-root / non-Device-Owner), jalur darurat sistem seperti *Safe Mode*, *Factory Reset*, atau perintah `adb` tetap tersedia agar perangkat tidak terkunci permanen bila pengguna lupa password.

## Struktur Proyek

```text
.github/workflows/release.yml
app/src/
├── main/
│   ├── AndroidManifest.xml
│   ├── res/
│   │   ├── drawable/
│   │   ├── mipmap-anydpi-v26/
│   │   ├── values/
│   │   └── xml/ (accessibility_service_config, device_admin_policies, file_paths)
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
│       ├── update/
│       │   ├── AppUpdateManager.kt
│       │   ├── AppVersionComparator.kt
│       │   └── GitHubReleaseParser.kt
│       └── ui/
│           ├── applist/AppListScreen.kt
│           ├── auth/AppAuthScreen.kt
│           ├── components/ (DrawableImage, PasswordTextField, UpdateDialog)
│           ├── dashboard/DashboardScreen.kt
│           ├── lockscreen/LockScreenActivity.kt
│           ├── settings/SettingsScreen.kt
│           ├── setup/SetupPasswordScreen.kt
│           └── theme/Theme.kt
└── test/java/com/appblocker/shield/
    ├── AppUpdateManagerTest.kt
    ├── PasswordManagerTest.kt
    └── UnlockSessionManagerTest.kt
```
