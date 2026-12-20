import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.Set;

public class ReplayGuard {
    private final Path nonceLogPath;
    private final Set<String> usedNonces = new HashSet<>();

    public ReplayGuard(String logFilePath) throws IOException {
        this.nonceLogPath = Path.of(logFilePath);
        if (Files.exists(nonceLogPath)) {
            usedNonces.addAll(Files.readAllLines(nonceLogPath));
        }
    }

    public boolean isReplay(String nonceBase64) {
        return usedNonces.contains(nonceBase64);
    }

    public void recordNonce(String nonceBase64) throws IOException {
        usedNonces.add(nonceBase64);
        Files.writeString(
                nonceLogPath,
                nonceBase64 + System.lineSeparator(),
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
        );
    }
}
