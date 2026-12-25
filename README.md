# PingPulse

Aplikasi Android **Speedtest & Monitor Ping Real-Time** untuk bermain game.

## Fitur Utama
- **Speedtest Real-Time**: Mengukur kecepatan Download, Upload, Ping, Jitter, dan Packet Loss.
- **Monitor Ping Game Live**: Grafik oscilloscope real-time dengan batas ideal (`35 ms`) dan waspada (`85 ms`).
- **Mode Saat Ngegame**:
  - **Mode Mengambang (PiP)**: Menampilkan angka ping live di jendela mini di atas game.
  - **Notifikasi Ping Real-Time**: Menampilkan ping, jitter, dan loss di panel notifikasi.
- **Server Kustom & Riwayat**: Simpan server game pilihan dan lihat riwayat hasil tes secara lokal.

## Cara Build & Rilis APK Otomatis di GitHub
1. Sinkronkan/push proyek ini ke repository GitHub Anda.
2. Buka tab **Actions** di repository GitHub → pilih workflow **Build & Release APK**.
3. Tekan **Run workflow** → isi tag (mis. `v1.0.0`) → tunggu proses selesai (±3–5 menit).
4. File **`PingPulse-v1.0.0.apk`** akan otomatis muncul di halaman **Releases** dan siap diunduh langsung ke HP Android Anda.
