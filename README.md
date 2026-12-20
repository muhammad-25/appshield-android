# AppShield (Bank-Friendly Edition)

**AppShield** adalah aplikasi Android native (**Kotlin + Jetpack Compose + Material 3**) untuk memblokir aplikasi pilihan agar hanya dapat dibuka dengan **password teks (huruf & angka)**, tetap mengunci aplikasi meski dihapus lalu di-install ulang, dilengkapi proteksi **anti-uninstall**, serta dirancang **ramah aplikasi perbankan** (seperti myBCA).

## Perubahan Utama `v1.4.0` (Bank-Friendly)

Untuk menghindari penolakan keamanan dari aplikasi perbankan (seperti *"Your device is not allowed to access myBCA"*), versi ini **menghapus seluruh izin berisiko tinggi**:
- **Tanpa `AccessibilityService`** (`BIND_ACCESSIBILITY_SERVICE` / `canRetrieveWindowContent`)
- **Tanpa `REQUEST_INSTALL_PACKAGES`** (pembaruan dibuka lewat browser)
- **Tanpa `QUERY_ALL_PACKAGES`** (diganti `<queries>` standar launcher Android)

Pemblokiran aplikasi berjalan menggunakan **`UsageStatsManager`** di dalam **`ProtectionForegroundService`** (`START_STICKY` + *auto-restart* + *exclude from Recent Apps*), sehingga tetap bekerja 24/7 dan tetap mengunci aplikasi yang di-uninstall lalu di-install ulang (berdasarkan `packageName`).

## Fitur Utama

- **Pemblokiran Real-Time Ramah Bank**: `UsageStatsManager` + `ProtectionForegroundService` memantau aplikasi aktif setiap 350ms dan memunculkan layar kunci overlay instan (`OverlayLockController`).
- **Tetap Terkunci Setelah Install Ulang**: Daftar blokir disimpan berdasarkan `packageName` dan sesi unlock lama otomatis di-reset saat `ACTION_PACKAGE_ADDED` terdeteksi.
- **Kunci Password Teks Aman**:
  - Minimal 6 karakter, wajib kombinasi huruf dan angka.
  - Disimpan sebagai hash **`PBKDF2WithHmacSHA256`** (120.000 iterasi) + salt acak 16-byte.
  - Proteksi *brute-force*: jeda waktu (*cooldown*) **30 detik** setelah 5 kali salah.
- **Proteksi Anti-Uninstall**: `DeviceAdminReceiver` + opsi kunci `Package Installer` / `Settings` (*Strict Mode*).
- **Tahan Latar Belakang (Infinix XOS & OEM Agresif)**:
  - Sembunyikan dari *Recent Apps* (`setExcludeFromRecents`, aktif secara default).
  - *Auto-restart* via `AlarmManager` saat tugas utama ditutup (`onTaskRemoved`).
  - Tombol pintas **Autostart** otomatis mengenali **Infinix / Phone Master**, Xiaomi, OPPO/Realme, dan Vivo.
- **Cek Update via GitHub Releases**: Mengecek versi terbaru otomatis dan membuka tautan unduhan APK di browser (tanpa izin `REQUEST_INSTALL_PACKAGES`).

## Pengaturan Izin di HP Android

1. Buat password teks utama saat pertama kali membuka AppShield.
2. Di tab **Beranda**, aktifkan 4 izin wajib:
   - **Akses Penggunaan (Mesin Utama)**
   - **Tampil di Atas Aplikasi Lain**
   - **Abaikan Penghemat Baterai**
   - **Device Administrator (Anti-Uninstall)**
3. Khusus **Infinix / XOS**, ketuk tombol **Buka** pada kartu **Autostart** → aktifkan **AppShield** di *Phone Master → Kotak Alat → Manajemen Mulai Otomatis*.
4. Di tab **Aplikasi**, aktifkan switch pada aplikasi yang ingin diblokir.

## Cara Build & Merilis Update Baru

```bash
# Menjalankan unit test
./gradlew testDebugUnitTest

# Membangun APK debug / release bertanda tangan permanen
./gradlew assembleDebug assembleRelease
```

Untuk merilis versi baru via GitHub Actions:
1. Naikkan `versionCode` dan `versionName` di `app/build.gradle.kts`.
2. Commit & push ke `main`, lalu buat dan push tag:
   ```bash
   git tag v1.5.0
   git push origin v1.5.0
   ```
