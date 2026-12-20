# WhoSfess (Who? Secret Menfess) - secure Anonymous Menfess

**WhoSfess** adalah sebuah aplikasi desktop berbasis java (swing) yang ditujukan untuk pengiriman pesan anonim (*menfess*) secara aman menggunakan skema **Hybrid Encryption**. Jadi sistem ini dirancang untuk melindungi kerahasiaan sebuah pesan, memberikan bukti kirim tanpa identitas (*anonymous receipt*), menjaga integritas paket, juga mencegah reply attack tanpa membebani pengguna akhir dengan istilah kriptografi teknis pada antarmuka.

## Fitur Keamanan & Pemetaan Kode

| Fitur Keamanan | Mekanisme Kriptografi | File & Fungsi Terkait |
| :--- | :--- | :--- |
| **Kerahasiaan Pesan** | AES-256-GCM (kunci sesi *ephemeral* acak tiap pesan) | `src/CryptoService.java` (`encryptMessage`, `decryptMessage`) |
| **Pertukaran Kunci** | RSA-2048-OAEP (SHA-256) | `src/KeyManager.java` (`generateRSAKeyPair`, `saveKeyPair`, `loadPublicKey`, `loadPrivateKey`) & `src/CryptoService.java` |
| **Integritas & Bukti Anonim** | GCM Authentication Tag (128-bit) + SHA-256 Receipt | `src/CryptoService.java` (`computeSha256`) |
| **Anti-Replay Attack** | Nonce/IV 96-bit unik + pencatatan *nonce* | `src/ReplayGuard.java` (`isReplay`, `recordNonce`) |

## Struktur Proyek

```text
WhoSfess/
├── src/
│   ├── KeyManager.java       # Generasi & manajemen kunci RSA-2048 (.pem)
│   ├── CryptoService.java    # Hybrid encryption (AES-256-GCM + RSA-OAEP + SHA-256)
│   ├── ReplayGuard.java      # Pelacakan nonce untuk mencegah replay attack
│   └── WhosfessGUI.java      # Antarmuka desktop Java Swing
├── tests/
│   └── SecurityTest.java     # Uji keamanan otomatis & benchmark performa
├── results/
│   └── benchmark.csv         # Data hasil pengujian performa (10x pengulangan)
├── docs/                     # Dokumentasi screenshot aplikasi & pengujian
├── .gitignore                # Mengecualikan folder keys/, bin/, used_nonces.txt
└── README.md
```

## Cara Menjalankan Proyek

Pastikan **JDK** (Java Development Kit) sudah terpasang. Buka terminal di root folder proyek:

1. **Compile seluruh kode:**
   ```powershell
   javac -d bin src\*.java tests\*.java
   ```

2. **Jalankan pengujian keamanan & benchmark:**
   ```powershell
   java -cp bin SecurityTest
   ```

3. **Jalankan aplikasi GUI:**
   ```powershell
   java -cp bin WhosfessGUI
   ```

## Hasil Pengujian Keamanan

Seluruh skenario pengujian otomatis pada `SecurityTest.java` berhasil lulus (**PASS**):

| Skenario Uji | Hasil | Keterangan |
| :--- | :---: | :--- |
| **TEST 1 — Normal** | `PASS` | Pesan berhasil dienkripsi dan didekripsi sesuai aslinya. |
| **TEST 2 — Replay Attack** | `PASS` | Ditolak otomatis karena paket menfess sudah pernah dibuka (`nonce` tercatat). |
| **TEST 3 — Wrong Key** | `PASS` | Dekripsi dengan kunci privat yang salah ditolak (`BadPaddingException`). |
| **TEST 4 — Tampering** | `PASS` | Modifikasi pada isi paket terdeteksi melalui ketidakcocokan *receipt* SHA-256. |


## Benchmark Performa

Pengujian dilakukan dengan **10× pengulangan** per ukuran *payload* menggunakan `SecurityTest.java` (data tersimpan di `results/benchmark.csv`):

| Ukuran Payload | Rata-rata Enkripsi (ms) | Rata-rata Dekripsi (ms) |
| :---: | :---: | :---: |
| 1 KB (1024 B) | 0.890 | 1.618 |
| 10 KB (10240 B) | 1.017 | 2.079 |
| 100 KB (102400 B) | 1.919 | 3.367 |
| 1 MB (1048576 B) | 16.482 | 17.256 |


## Dokumentasi Antarmuka & Pengujian

### 1. Pengaturan Kunci Admin
![Pengaturan Kunci](docs/01_setup_key.png)

### 2. Kirim Pesan Anonim & Kode Resi
![Kirim Pesan](docs/02_kirim_pesan.png)

### 3. Isi File `.menfess` (Ciphertext)
![File Menfess](docs/03_file_menfess.png)

### 4. Baca Pesan (Valid & Asli)
![Baca Pesan Valid](docs/04_baca_valid.png)

### 5. Proteksi Anti-Replay Attack
![Replay Rejected](docs/05_replay_rejected.png)

### 6. Output Terminal `SecurityTest` & Benchmark
![Security Test](docs/06_security_test.png)


## Keterbatasan (Limitations)

* **Metadata Jaringan:** Sistem mengenkripsi konten dan memberikan resi tanpa identitas, namun tidak menyembunyikan metadata jaringan (seperti alamat IP) apabila file dikirim melalui jaringan publik tanpa lapisan anonimitas tambahan (misalnya Tor/VPN).
* **Penyimpanan Nonce Lokal:** `ReplayGuard` menggunakan file teks lokal (`used_nonces.txt`) sehingga cocok untuk simulasi satu instansi admin, namun perlu diganti basis data terpusat untuk skala produksi.
* **Kunci Privat Tanpa Passphrase:** File `admin_private.pem` belum dienkripsi menggunakan *passphrase* tambahan saat disimpan di disk lokal.

## AI Disclosure

pengembangan proyek ini memanfaatkan bantuan dari gemini AI untuk diskusi dan brainstorming terkait perancangan arsitektur. Seluruh kode sumber, eksekusi, pengujian, analisis hasil benchmark, dan keputusan implementasi semua diverifikasi langsung oleh penulis.
