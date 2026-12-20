Raissa Bunga Astrella 
F1D02410087

final ver:tag 1.0
# WhoSfess (Who? Secret Menfess) - secure Anonymous Menfess

**WhoSfess** is a Java-based (Swing) desktop application aimed at sending anonymous messages (*menfess*) securely using a **Hybrid Encryption** scheme. So this system is designed to protect the secrecy of a message, provide proof of sending without revealing identity (*anonymous receipt*), maintain packet integrity, and also prevent reply attacks without burdening the end user with technical cryptography terms on the interface.

## Objectives
1. Only the administrator (holder of the RSA private key) can read a submitted message.
2. Any modification of a packet in transit must be detected.
3. A captured packet must not be accepted a second time (replay).
4. The sender receives a tracking code (receipt) without any identity being stored in the packet.

## Features
 
- Key pair setup for the administrator (RSA-2048, PEM files).
- Anonymous message encryption into a `.menfess` text packet.
- Anonymous receipt (tracking code) with a copy button.
- Message reading with verification (nonce check, receipt check, authenticated decryption).
- Persistent replay protection (`used_nonces.txt`).
- Automated functional, negative and performance tests.
 
## Algorithms and Parameters
 
| Security Feature | Cryptography Mechanism | Related Files & Functions |
| :--- | :--- | :--- |
| **Message Confidentiality** | AES-256-GCM (random *ephemeral* session key per message, 96-bit random IV, 128-bit tag, no associated data) | `src/CryptoService.java` (`encryptMessage`, `decryptMessage`) |
| **Key Transport** | RSA-2048 with OAEP, transformation `RSA/ECB/OAEPWithSHA-256AndMGF1Padding` (OAEP digest SHA-256; with this JCA name the MGF1 function defaults to SHA-1) | `src/KeyManager.java` (`generateRSAKeyPair`, `saveKeyPair`, `loadPublicKey`, `loadPrivateKey`) & `src/CryptoService.java` |
| **Integrity & Anonymous Proof** | GCM authentication tag + unkeyed SHA-256 receipt over `KEY‖IV‖TS‖DATA` | `src/CryptoService.java` (`computeSha256`) |
| **Anti-Replay Attack** | Unique 96-bit nonce/IV + persistent nonce log | `src/ReplayGuard.java` (`isReplay`, `recordNonce`) |
 
Key management: a fresh AES key and IV are generated for every message and never stored. The administrator's public key is shared with senders; the private key stays on the administrator's machine and must never be committed (the `keys/` folder is listed in `.gitignore`).

## Architecture
 
```mermaid
flowchart LR
  subgraph Sender
    S1[Fresh AES-256 key K + 96-bit IV] --> S2[AES-256-GCM encrypt message]
    S2 --> S3[RSA-OAEP wrap K with admin public key]
    S3 --> S4[TS + SHA-256 receipt]
  end
  S4 --> P[(.menfess packet: KEY, IV, TS, DATA, RECEIPT)]
  P --> A1
  subgraph Administrator
    A1{IV already in nonce log?} -- yes --> R[Reject]
    A1 -- no --> A2{Receipt matches?}
    A2 -- no --> R
    A2 -- yes --> A3[RSA-OAEP unwrap K with private key]
    A3 --> A4{GCM tag valid?}
    A4 -- no --> R
    A4 -- yes --> A5[Record IV, show message]
  end
```
 
Packet format (plain text, one field per line): `KEY=` (Base64, RSA-wrapped session key), `IV=`, `TS=` (Unix seconds), `DATA=` (Base64 ciphertext + tag), `RECEIPT=` (hex SHA-256).

## Project Structure
 
```text
WhoSfess/
├── src/
│   ├── KeyManager.java        # RSA-2048 key generation & management (.pem)
│   ├── CryptoService.java     # Hybrid encryption (AES-256-GCM + RSA-OAEP + SHA-256)
│   ├── ReplayGuard.java       # Nonce tracking to prevent replay attacks
│   └── WhosfessGUI.java       # Java Swing desktop interface
├── tests/
│   ├── SecurityTest.java      # Tests T1-T4 and performance benchmark
│   └── ExtraSecurityTest.java # Additional negative tests T5-T10
├── results/
│   ├── benchmark.csv          # Benchmark data (10 repetitions)
│   └── extra_security_test.txt# Output of ExtraSecurityTest
├── docs/                      # Screenshots of the application and tests
├── .gitignore                 # Excludes keys/, bin/, used_nonces.txt
└── README.md
```

## Prerequisites
 
- **JDK 24 (tested with 24.0.2)** (`java -version` and `javac -version` must both work).
- No external libraries or dependency manifest are needed: the project uses only the standard Java Cryptography Architecture (JCA) and Swing.

## Installation
 
Open a terminal in the project's root folder and compile everything:
 
```powershell
javac -d bin src/*.java tests/*.java
```

## How to Run the Project

1. **Admin key setup** (tab *Pengaturan Kunci*): generate the key pair. Give `admin_public.pem` to senders.
2. **Send a message** (tab *Kirim Pesan*): choose the recipient public key, type the message and press *Kunci & Simpan Pesan (.menfess)*. Save the `.menfess` file and keep the **Kode Resi Anonim** (copy it with *Salin Resi*).
3. **Read a message** (tab *Baca Pesan*): choose the private key and the `.menfess` file, then press *Verifikasi & Buka Pesan*. A valid packet shows "Pesan valid & asli" with the start of its receipt; a replayed, tampered or wrongly keyed packet is rejected with a message.
 
Run the GUI:
 
```powershell
java -cp bin WhosfessGUI
```
 
## Testing
 
```powershell
java -cp bin SecurityTest
java -cp bin ExtraSecurityTest
java -cp bin ExtraSecurityTest | Out-File -Encoding utf8 results/extra_security_test.txt
```
 
`SecurityTest` also overwrites `results/benchmark.csv`; run it only when you want to refresh the benchmark.

## Security Test Results

### Security and functional test results
 
| ID | Scenario | Observed outcome | Result |
| :--- | :--- | :--- | :---: |
| T1 | Valid message, correct key | Plaintext recovered | `PASS` |
| T2 | Same packet opened twice | Second read refused (replay) | `PASS` |
| T3 | Decrypt with wrong private key | `BadPaddingException` | `PASS` |
| T4 | One ciphertext character changed | SHA-256 receipt mismatch | `PASS` |
| T5 | Ciphertext changed, receipt recomputed | `AEADBadTagException` (GCM tag) | `PASS` |
| T6 | IV mutated to dodge the nonce log, receipt recomputed | `AEADBadTagException` | `PASS` |
| T7 | Replay after application restart | Refused from the persisted log | `PASS` |
| T8 | Timestamp changed, receipt recomputed | **Accepted** (timestamp is not authenticated by GCM) | Known limitation |
| T9 | Receipt field altered | SHA-256 mismatch | `PASS` |
| T10 | 10,000 encryptions | 10,000 distinct IVs | `PASS` |
 
T1-T4 are in `tests/SecurityTest.java`; T5-T10 are in `tests/ExtraSecurityTest.java` (output saved in `results/extra_security_test.txt`).


### Performance benchmark
 
Mean of **10 repetitions** per payload size (data in `results/benchmark.csv`). Encryption includes key/IV generation, AES-GCM, RSA wrapping, SHA-256 and Base64; decryption includes nonce lookup, receipt check, RSA unwrapping, GCM decryption and the nonce-file append. No warm-up phase was used.
 
| Payload Size | Avg. Encryption (ms) | Avg. Decryption (ms) |
| :---: | :---: | :---: |
| 1 KB (1024 B) | 1.169 | 2.546 |
| 10 KB (10240 B) | 1.487 | 2.491 |
| 100 KB (102400 B) | 2.075 | 3.547 |
| 1 MB (1048576 B) | 16.295 | 19.248 |
 
Test environment: Windows 11 Home Single Language (10.0.26300), Intel Core Ultra 7, 16 GB RAM, Oracle Java SE 24.0.2 (HotSpot 64-Bit Server VM).


## Interface & Testing Documentation

### 1. Admin Key Setup
![Key Setup](docs/01_setup_key.png)

### 2. Send Anonymous Message & Tracking Code
![Send Message](docs/02_kirim_pesan.png)

### 3. Fill `.menfess` File (Ciphertext)
![Menfess File](docs/03_file_menfess.png)

### 4. Read Message (Valid & Original)
![Read Valid Message](docs/04_baca_valid.png)

### 5. Anti-Replay Attack Protection
![Replay Rejected](docs/05_replay_rejected.png)

### 6. `SecurityTest` Terminal Output & Benchmark
![Security Test](docs/06_security_test.png)


## Limitations

* **Unauthenticated timestamp (T8):** `TS` is covered only by the unkeyed SHA-256 receipt, not by AES-GCM, so it can be rewritten without detection. Planned fix: pass `TS` (and `KEY`) as GCM associated data and reject packets outside a time window.
* **Receipt is not a signature:** it is an unkeyed SHA-256 checksum and tracking code; anyone holding the packet can compute it. Real integrity comes from the GCM tag.
* **No sender authentication:** anyone who has the public key can submit a message (by design, for anonymity), so spam control needs a separate mechanism.
* **Network Metadata:** content is encrypted and receipts carry no identity, but IP addresses and similar metadata are not hidden unless an extra anonymity layer (e.g., Tor/VPN) is used.
* **Local Nonce Storage:** `ReplayGuard` keeps all IVs in memory and in a text file; it suits a single administrator instance and should be replaced by a database with a unique constraint for production scale.
* **Private Key Without Passphrase:** `admin_private.pem` is not encrypted with a passphrase on disk.
* **Benchmark scope:** single machine, 10 repetitions, no warm-up and no variance reported.

## AI Disclosure

This project development makes use of help from Gemini AI for discussions and brainstorming related to architectural design. All the source code, execution, testing, benchmark result analysis, and implementation decisions are all directly verified by the author.
