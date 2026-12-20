# WhoSfess (Who? Secret Menfess) - secure Anonymous Menfess

**WhoSfess** is a Java-based (Swing) desktop application aimed at sending anonymous messages (*menfess*) securely using a **Hybrid Encryption** scheme. So this system is designed to protect the secrecy of a message, provide proof of sending without revealing identity (*anonymous receipt*), maintain packet integrity, and also prevent reply attacks without burdening the end user with technical cryptography terms on the interface.

## Security Features & Code Mapping

| Security Feature | Cryptography Mechanism | Related Files & Functions |
| :--- | :--- | :--- |
| **Message Confidentiality** | AES-256-GCM (random *ephemeral* session key per message) | `src/CryptoService.java` (`encryptMessage`, `decryptMessage`) |
| **Key Exchange** | RSA-2048-OAEP (SHA-256) | `src/KeyManager.java` (`generateRSAKeyPair`, `saveKeyPair`, `loadPublicKey`, `loadPrivateKey`) & `src/CryptoService.java` |
| **Integrity & Anonymous Proof** | GCM Authentication Tag (128-bit) + SHA-256 Receipt | `src/CryptoService.java` (`computeSha256`) |
| **Anti-Replay Attack** | Unique 96-bit Nonce/IV + nonce logging | `src/ReplayGuard.java` (`isReplay`, `recordNonce`) |

## Project Structure

```text
WhoSfess/
├── src/
│ ├── KeyManager.java # RSA-2048 key generation & management (.pem)
│ ├── CryptoService.java # Hybrid encryption (AES-256-GCM + RSA-OAEP + SHA-256)
│ ├── ReplayGuard.java # Nonce tracking to prevent replay attacks
│ └── WhosfessGUI.java # Java Swing desktop interface
├── tests/
│ └── SecurityTest.java # Automated security tests & performance benchmarks
├── results/
│ └── benchmark.csv # Performance test results data (10x repetition)
├── docs/ # Documentation with app screenshots & tests
├── .gitignore # Exclude keys/, bin/, used_nonces.txt folders
└── README.md
```

## How to Run the Project

Make sure **JDK** (Java Development Kit) is installed. Open a terminal in the project's root folder:

1. **Compile all the code:**
```powershell
javac -d bin src*.java tests*.java
```

2. **Run security tests & benchmarks:**
```powershell
java -cp bin SecurityTest
```

3. **Run the GUI application:**
```powershell
java -cp bin WhosfessGUI
```

## Security Test Results

All automated test scenarios in `SecurityTest.java` passed (**PASS**):

| Test Scenario | Result | Notes |
| :--- | :---: | :--- |
| **TEST 1 — Normal** | `PASS` | Message was successfully encrypted and decrypted as original. |
| **TEST 2 — Replay Attack** | `PASS` | Automatically rejected because the message packet had already been opened (`nonce` recorded). |
| **TEST 3 — Wrong Key** | `PASS` | Decryption with the wrong private key was rejected (`BadPaddingException`). |
| **TEST 4 — Tampering** | `PASS` | Modifications to the packet content were detected via SHA-256 receipt mismatch. |


## Performance Benchmark

Testing was done with **10× repetitions** for each payload size using `SecurityTest.java` (data saved in `results/benchmark.csv`):

| Payload Size | Avg. Encryption (ms) | Avg. Decryption (ms) |
| :---: | :---: | :---: |
| 1 KB (1024 B) | 0.890 | 1.618 |
| 10 KB (10240 B) | 1.017 | 2.079 |
| 100 KB (102400 B) | 1.919 | 3.367 |
| 1 MB (1048576 B) | 16.482 | 17.256 |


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

* **Network Metadata:** The system encrypts content and provides receipts without identity, but it doesn’t hide network metadata (like IP addresses) if files are sent over a public network without extra anonymity layers (e.g., Tor/VPN).
* **Local Nonce Storage:** `ReplayGuard` uses a local text file (`used_nonces.txt`), making it suitable for a single admin instance simulation, but it needs to be replaced with a centralized database for production scale.
* **Private Key Without Passphrase:** The `admin_private.pem` file is not yet encrypted with an additional passphrase when stored on the local disk.

## AI Disclosure

This project development makes use of help from Gemini AI for discussions and brainstorming related to architectural design. All the source code, execution, testing, benchmark result analysis, and implementation decisions are all directly verified by the author.
