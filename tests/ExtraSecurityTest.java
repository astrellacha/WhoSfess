import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;

/** Additional negative tests for WhoSfess (T5-T8). Run from project root: java -cp bin ExtraSecurityTest */
public class ExtraSecurityTest {
    static CryptoService.MenfessPacket rebuild(CryptoService.MenfessPacket p, String key, String iv,
                                               String data, long ts) throws Exception {
        String receipt = CryptoService.computeSha256(key + iv + ts + data); // attacker recomputes unkeyed receipt
        return new CryptoService.MenfessPacket(key, iv, data, ts, receipt);
    }
    static void report(String name, boolean pass, String note) {
        System.out.printf("[%-34s]: %s (%s)%n", name, pass ? "PASS" : "FAIL", note);
    }
    public static void main(String[] args) throws Exception {
        KeyPair admin = KeyManager.generateRSAKeyPair();
        String msg = "extra test message";
        Path log = Files.createTempFile("extra_nonce", ".txt");

        // T5: modify ciphertext AND recompute receipt -> must be stopped by the GCM tag
        ReplayGuard g1 = new ReplayGuard(log.toString());
        CryptoService.MenfessPacket p = CryptoService.encryptMessage(msg, admin.getPublic());
        String badData = (p.ciphertextBase64.charAt(0) == 'A' ? "B" : "A") + p.ciphertextBase64.substring(1);
        try {
            CryptoService.decryptMessage(rebuild(p, p.encryptedKeyBase64, p.ivBase64, badData, p.timestamp),
                    admin.getPrivate(), g1);
            report("T5 ciphertext+receipt forged", false, "accepted");
        } catch (Exception e) { report("T5 ciphertext+receipt forged", true, e.getClass().getSimpleName()); }

        // T6: change IV (evade nonce log) AND recompute receipt -> GCM must reject
        CryptoService.MenfessPacket q = CryptoService.encryptMessage(msg, admin.getPublic());
        CryptoService.decryptMessage(q, admin.getPrivate(), g1); // legitimate first read
        byte[] iv = java.util.Base64.getDecoder().decode(q.ivBase64);
        iv[0] ^= 0x01;
        String newIv = java.util.Base64.getEncoder().encodeToString(iv);
        try {
            CryptoService.decryptMessage(rebuild(q, q.encryptedKeyBase64, newIv, q.ciphertextBase64, q.timestamp),
                    admin.getPrivate(), g1);
            report("T6 IV mutated to dodge replay", false, "accepted");
        } catch (Exception e) { report("T6 IV mutated to dodge replay", true, e.getClass().getSimpleName()); }

        // T7: nonce log survives restart (new ReplayGuard instance, same file)
        ReplayGuard g2 = new ReplayGuard(log.toString());
        try {
            CryptoService.decryptMessage(q, admin.getPrivate(), g2);
            report("T7 replay after restart", false, "accepted");
        } catch (SecurityException e) { report("T7 replay after restart", true, "rejected from persisted log"); }

        // T8: timestamp altered + receipt recomputed -> (expected weakness) is it accepted?
        CryptoService.MenfessPacket r = CryptoService.encryptMessage(msg, admin.getPublic());
        try {
            String out = CryptoService.decryptMessage(
                    rebuild(r, r.encryptedKeyBase64, r.ivBase64, r.ciphertextBase64, r.timestamp + 86400),
                    admin.getPrivate(), new ReplayGuard(Files.createTempFile("x", ".txt").toString()));
            System.out.println("[T8 timestamp forged (limitation)  ]: ACCEPTED -> TS not authenticated by GCM; plaintext=" + out.equals(msg));
        } catch (Exception e) { System.out.println("[T8 timestamp forged (limitation)  ]: rejected " + e.getClass().getSimpleName()); }

        // T9: receipt field alone modified -> rejected
        CryptoService.MenfessPacket s = CryptoService.encryptMessage(msg, admin.getPublic());
        try {
            CryptoService.decryptMessage(new CryptoService.MenfessPacket(s.encryptedKeyBase64, s.ivBase64,
                    s.ciphertextBase64, s.timestamp, "0".repeat(64)), admin.getPrivate(),
                    new ReplayGuard(Files.createTempFile("y", ".txt").toString()));
            report("T9 receipt altered", false, "accepted");
        } catch (SecurityException e) { report("T9 receipt altered", true, "SHA-256 mismatch"); }

        // T10: ciphertext uniqueness / IV uniqueness over 10,000 encryptions
        java.util.HashSet<String> ivs = new java.util.HashSet<>();
        for (int i = 0; i < 10000; i++) ivs.add(CryptoService.encryptMessage("m", admin.getPublic()).ivBase64);
        report("T10 IV uniqueness (10,000 msgs)", ivs.size() == 10000, ivs.size() + " distinct IVs");
        Files.deleteIfExists(log);
    }
}