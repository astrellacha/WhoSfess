import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.Base64;

public class CryptoService {
    private static final int AES_KEY_SIZE = 256;
    private static final int GCM_IV_LENGTH = 12;   // 96-bit nonce (standar NIST untuk GCM)
    private static final int GCM_TAG_LENGTH = 128; // 128-bit authentication tag

    public static class MenfessPacket {
        public final String encryptedKeyBase64;
        public final String ivBase64;
        public final String ciphertextBase64;
        public final long timestamp;
        public final String receiptHash; // Bukti kirim anonim (SHA-256)

        public MenfessPacket(String encryptedKeyBase64, String ivBase64,
                             String ciphertextBase64, long timestamp, String receiptHash) {
            this.encryptedKeyBase64 = encryptedKeyBase64;
            this.ivBase64 = ivBase64;
            this.ciphertextBase64 = ciphertextBase64;
            this.timestamp = timestamp;
            this.receiptHash = receiptHash;
        }

        // Format sederhana 1 file teks (.menfess)
        public String serialize() {
            return String.join("\n",
                    "KEY=" + encryptedKeyBase64,
                    "IV=" + ivBase64,
                    "TS=" + timestamp,
                    "DATA=" + ciphertextBase64,
                    "RECEIPT=" + receiptHash
            );
        }

        public static MenfessPacket deserialize(String content) {
            String[] lines = content.split("\\R");
            String key = null, iv = null, data = null, receipt = null;
            long ts = 0;

            for (String line : lines) {
                if (line.startsWith("KEY=")) key = line.substring(4);
                else if (line.startsWith("IV=")) iv = line.substring(3);
                else if (line.startsWith("TS=")) ts = Long.parseLong(line.substring(3));
                else if (line.startsWith("DATA=")) data = line.substring(5);
                else if (line.startsWith("RECEIPT=")) receipt = line.substring(8);
            }

            if (key == null || iv == null || data == null || receipt == null) {
                throw new IllegalArgumentException("Format file .menfess tidak valid atau rusak!");
            }
            return new MenfessPacket(key, iv, data, ts, receipt);
        }
    }

    // SISI PENGIRIM ANONIM: Enkripsi pesan -> hasilkan paket .menfess + receipt SHA-256
    public static MenfessPacket encryptMessage(String message, PublicKey adminPublicKey) throws Exception {
        // 1. Buat kunci sesi AES-256 acak (ephemeral)
        KeyGenerator keyGen = KeyGenerator.getInstance("AES");
        keyGen.init(AES_KEY_SIZE, new SecureRandom());
        SecretKey aesKey = keyGen.generateKey();

        // 2. Buat IV/Nonce acak 12 byte
        byte[] iv = new byte[GCM_IV_LENGTH];
        new SecureRandom().nextBytes(iv);

        // 3. Enkripsi pesan dengan AES-256-GCM
        Cipher aesCipher = Cipher.getInstance("AES/GCM/NoPadding");
        aesCipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_LENGTH, iv));
        byte[] ciphertext = aesCipher.doFinal(message.getBytes(StandardCharsets.UTF_8));

        // 4. Enkripsi kunci sesi AES dengan RSA-OAEP milik Admin
        Cipher rsaCipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        rsaCipher.init(Cipher.ENCRYPT_MODE, adminPublicKey);
        byte[] encryptedAesKey = rsaCipher.doFinal(aesKey.getEncoded());

        // 5. Encode Base64 + Timestamp + SHA-256 Receipt
        String encKeyB64 = Base64.getEncoder().encodeToString(encryptedAesKey);
        String ivB64 = Base64.getEncoder().encodeToString(iv);
        String cipherB64 = Base64.getEncoder().encodeToString(ciphertext);
        long timestamp = Instant.now().getEpochSecond();

        String receiptHash = computeSha256(encKeyB64 + ivB64 + timestamp + cipherB64);
        return new MenfessPacket(encKeyB64, ivB64, cipherB64, timestamp, receiptHash);
    }

    // SISI ADMIN: Verifikasi anti-replay, integritas, lalu dekripsi pesan
    public static String decryptMessage(MenfessPacket packet, PrivateKey adminPrivateKey,
                                        ReplayGuard replayGuard) throws Exception {
        // 1. Cek anti-replay
        if (replayGuard.isReplay(packet.ivBase64)) {
            throw new SecurityException("REPLAY ATTACK TERDETEKSI! Paket menfess ini sudah pernah dibaca.");
        }

        // 2. Verifikasi SHA-256 receipt
        String expectedReceipt = computeSha256(
                packet.encryptedKeyBase64 + packet.ivBase64 + packet.timestamp + packet.ciphertextBase64
        );
        if (!expectedReceipt.equals(packet.receiptHash)) {
            throw new SecurityException("TAMPERING TERDETEKSI! Hash receipt SHA-256 tidak cocok.");
        }

        // 3. Dekripsi kunci sesi AES dengan RSA-OAEP
        byte[] encryptedAesKey = Base64.getDecoder().decode(packet.encryptedKeyBase64);
        Cipher rsaCipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        rsaCipher.init(Cipher.DECRYPT_MODE, adminPrivateKey);
        byte[] aesKeyBytes = rsaCipher.doFinal(encryptedAesKey);
        SecretKey aesKey = new SecretKeySpec(aesKeyBytes, "AES");

        // 4. Dekripsi pesan dengan AES-256-GCM (otomatis menolak jika ciphertext diubah 1 byte)
        byte[] iv = Base64.getDecoder().decode(packet.ivBase64);
        byte[] ciphertext = Base64.getDecoder().decode(packet.ciphertextBase64);
        Cipher aesCipher = Cipher.getInstance("AES/GCM/NoPadding");
        aesCipher.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_LENGTH, iv));
        byte[] plaintextBytes = aesCipher.doFinal(ciphertext);

        // 5. Catat nonce setelah berhasil didekripsi
        replayGuard.recordNonce(packet.ivBase64);

        return new String(plaintextBytes, StandardCharsets.UTF_8);
    }

    public static String computeSha256(String input) throws NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : hash) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }
}
