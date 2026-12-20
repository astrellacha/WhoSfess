import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;

public class SecurityTest {
    public static void main(String[] args) throws Exception {
        System.out.println("=== WHOSFESS SECURITY & PERFORMANCE TEST ===");

        // Siapkan keypair admin dan keypair penyerang (palsu)
        KeyPair adminKeys = KeyManager.generateRSAKeyPair();
        KeyPair wrongKeys = KeyManager.generateRSAKeyPair();
        Path tempLog = Files.createTempFile("whosfess_test_nonces", ".txt");
        ReplayGuard guard = new ReplayGuard(tempLog.toString());

        String sampleMsg = "Halo admin, ini menfess rahasia uji coba Whosfess!";

        // 1. Normal Functionality Test
        CryptoService.MenfessPacket packet = CryptoService.encryptMessage(sampleMsg, adminKeys.getPublic());
        String decrypted = CryptoService.decryptMessage(packet, adminKeys.getPrivate(), guard);
        System.out.println("[TEST 1 - Normal]       : " + (sampleMsg.equals(decrypted) ? "PASS" : "FAIL"));

        // 2. Replay Attack Test
        try {
            CryptoService.decryptMessage(packet, adminKeys.getPrivate(), guard);
            System.out.println("[TEST 2 - Replay]       : FAIL (seharusnya ditolak)");
        } catch (SecurityException e) {
            System.out.println("[TEST 2 - Replay]       : PASS (" + e.getMessage() + ")");
        }

        // 3. Wrong Key Test
        CryptoService.MenfessPacket packet2 = CryptoService.encryptMessage(sampleMsg, adminKeys.getPublic());
        try {
            CryptoService.decryptMessage(packet2, wrongKeys.getPrivate(), guard);
            System.out.println("[TEST 3 - Wrong Key]    : FAIL (seharusnya ditolak)");
        } catch (Exception e) {
            System.out.println("[TEST 3 - Wrong Key]    : PASS (Ditolak: " + e.getClass().getSimpleName() + ")");
        }

        // 4. Tampering Test (ubah 1 karakter ciphertext)
        String tamperedCipher = "A" + packet2.ciphertextBase64.substring(1);
        CryptoService.MenfessPacket tamperedPacket = new CryptoService.MenfessPacket(
                packet2.encryptedKeyBase64, packet2.ivBase64, tamperedCipher,
                packet2.timestamp, packet2.receiptHash
        );
        try {
            CryptoService.decryptMessage(tamperedPacket, adminKeys.getPrivate(), guard);
            System.out.println("[TEST 4 - Tampering]    : FAIL (seharusnya ditolak)");
        } catch (SecurityException e) {
            System.out.println("[TEST 4 - Tampering]    : PASS (" + e.getMessage() + ")");
        }

        // 5. Performance Benchmark -> results/benchmark.csv
        runBenchmark(adminKeys);
        Files.deleteIfExists(tempLog);
    }

    private static void runBenchmark(KeyPair adminKeys) throws Exception {
        int[] sizesBytes = {1024, 10240, 102400, 1048576}; // 1 KB, 10 KB, 100 KB, 1 MB
        int repetitions = 10;

        StringBuilder csv = new StringBuilder("Size_Bytes,Avg_Encrypt_ms,Avg_Decrypt_ms\n");
        System.out.println("\n=== BENCHMARK (" + repetitions + "x repetitions) ===");

        for (int size : sizesBytes) {
            String payload = "X".repeat(size);
            long totalEnc = 0;
            long totalDec = 0;

            for (int i = 0; i < repetitions; i++) {
                Path benchLog = Files.createTempFile("bench_nonce", ".txt");
                ReplayGuard g = new ReplayGuard(benchLog.toString());

                long t0 = System.nanoTime();
                CryptoService.MenfessPacket p = CryptoService.encryptMessage(payload, adminKeys.getPublic());
                long t1 = System.nanoTime();
                CryptoService.decryptMessage(p, adminKeys.getPrivate(), g);
                long t2 = System.nanoTime();

                totalEnc += (t1 - t0);
                totalDec += (t2 - t1);
                Files.deleteIfExists(benchLog);
            }

            double avgEncMs = (totalEnc / (double) repetitions) / 1_000_000.0;
            double avgDecMs = (totalDec / (double) repetitions) / 1_000_000.0;
            System.out.printf("Size: %7d B | Encrypt: %.3f ms | Decrypt: %.3f ms%n", size, avgEncMs, avgDecMs);
            csv.append(String.format("%d,%.3f,%.3f%n", size, avgEncMs, avgDecMs));
        }

        Files.createDirectories(Path.of("results"));
        Files.writeString(Path.of("results/benchmark.csv"), csv.toString());
        System.out.println("Hasil benchmark tersimpan di results/benchmark.csv");
    }
}
