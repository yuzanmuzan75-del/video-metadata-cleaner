# Panduan Servis HP

APK panduan diagnosis & perbaikan HP untuk teknisi — **alat bantu ingatan**: otak tidak bisa menyimpan semua model HP dan semua tool satu per satu. Semua isi aplikasi berbahasa Indonesia dan bisa dibuka **offline** (tanpa internet) di rumah klien.

## Isi aplikasi

- **Diagnosis (14 gejala)** — alur tanya-jawab berurutan (cek ini → kalau ya lakukan itu, kalau tidak lanjut cek berikut): bootloop, mati total, hang/lemot, lupa pola/PIN/sandi, lupa akun Google/Samsung, tidak ada sinyal, WiFi, baterai boros/mati mendadak, layar sentuh tidak respon, HP panas, kamera error, speaker/mic, penyimpanan penuh, aplikasi force close.
- **Solusi (12 panduan)** — langkah-demi-langkah: wipe cache, factory reset via recovery, safe mode, flash firmware stock (butuh PC), reset jaringan, bersih penyimpanan, backup, masuk download/fastboot mode, diagnosis jalur charging, test point & mode servis, bongkar aman, diagnosis sinyal/RF.
- **Daftar HP (64 model, 9 merek)** — Samsung, Xiaomi, Oppo, Vivo, Realme, Infinix, Tecno, Asus, Google — tiap model: chipset, kombinasi recovery, download/fastboot, tool berurutan, rute firmware, catatan. Bisa dicari & difilter per merek.
- **Urutan tool per prosedur (7 prosedur)** — daftar bernomor yang harus disiapkan dari langkah 1: flash Samsung, flash MediaTek, flash Xiaomi, reset/recovery, diagnosis charging, ganti baterai, test point/EDL.
- **Skema/diagram (11 gambar SVG buatan sendiri, offline)** — kombinasi tombol recovery, layar recovery, download mode, fastboot, alur bootloop, kabel flash, ejector SIM, jalur charging, test point, urutan bongkar, jalur sinyal.
- **Alat (jalan di HP)** — info perangkat asli (model, Android, RAM, penyimpanan), info baterai asli (level, suhu, kesehatan, tegangan), perintah ADB/fastboot siap salin, tes cepat perangkat (checklist).
- **Pelanggan** — catatan pelanggan & riwayat servis + riwayat diagnosis, tersimpan offline di HP.
- **Peralatan** — checklist peralatan kunjungan rumah + daftar wajib bawa per jenis pekerjaan.
- **Info Resmi** — 14 link resmi saja (pemulihan akun Google/Samsung, Find My Device, Smart Switch, dukungan merek, MTKClient, SP Flash Tool, platform-tools Google).

## ⛔ Aturan wajib — verifikasi pemilik

**Semua klien HARUS bawa nota pembelian atau dus HP.** Tanpa nota/dus, HP tidak diterima — apalagi HP yang terkunci / lupa sandi. Kalau tidak ada bukti, arahkan ke service center resmi. Aturan ini ada di halaman awal aplikasi, di awal setiap alur HP terkunci/lupa sandi, di panduan factory reset, dan sebagai checkbox di form pelanggan.

## Batas aplikasi (jujur)

- Aplikasi ini **HANYA** berisi diagnosis & panduan resmi/legal. **Tidak ada** instruksi/link/tool bypass FRP, bypass kunci layar, atau bypass akun.
- Untuk HP terkunci/lupa sandi, panduannya hanya: pemulihan akun resmi (Google/Samsung) atau factory reset via recovery dengan izin pemilik — setelah reset, HP tetap meminta akun asli pemiliknya (FRP).
- Reboot ke recovery/download **tidak bisa** dilakukan aplikasi biasa (butuh izin sistem/root) — pakai kombinasi tombol fisik atau ADB dari PC.
- Flash firmware (Odin, SP Flash Tool, MTKClient, EDL) **butuh PC/laptop** — tidak bisa dibundel ke APK. Aplikasi hanya memberi urutan tool + link resmi + daftar yang harus dibawa.
- Skema/diagram di aplikasi adalah **diagram umum buatan sendiri**, bukan skema board resmi per model. Letak test point & titik ukur berbeda tiap model — cek service manual model itu.

## Teknis

- Aplikasi Android native (Java) + WebView, konten di `android/app/src/main/assets/index.html` (satu file, offline).
- Package `com.muse.phoneservice`, version 1.0.0 (versionCode 1), minSdk 24, targetSdk 36.
- Build: GitHub Actions (`.github/workflows/build-android.yml`) — Java 21, Gradle 8.14.3, AGP 8.13.0. Pin sama seperti repo Moyejuluk yang terbukti jalan.
- Tool di dalam APK memakai API Android resmi (Build, BatteryManager, StatFs, ActivityManager) — tanpa root.

## Instalasi

Uninstall versi lama dulu bila ada, lalu install APK debug (tanda tangan debug, untuk pemakaian pribadi).
