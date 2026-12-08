package nl.penguintijn.nochatreports.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigUtilTest {

    @TempDir
    Path tempDir;

    @Test
    void createsDataFolderAndDefaultConfig() throws IOException {
        CollectingLog log = new CollectingLog();
        Path folder = tempDir.resolve("NoChatReports");
        Path configFile = ConfigUtil.ensureDefault(folder, log);

        assertTrue(Files.isDirectory(folder));
        assertTrue(Files.isRegularFile(configFile));
        assertTrue(Files.readString(configFile, StandardCharsets.UTF_8).contains("safe-server-ping: true"));
        assertTrue(log.info.stream().anyMatch(line -> line.contains("Created a default configuration")));
    }

    @Test
    void doesNotOverwriteExistingConfig() throws IOException {
        CollectingLog log = new CollectingLog();
        Path folder = tempDir.resolve("NoChatReports");
        ConfigUtil.ensureDefault(folder, log);
        Path configFile = folder.resolve(ConfigUtil.CONFIG_FILE_NAME);
        Files.writeString(configFile, "strip-chat-signatures: false\n", StandardCharsets.UTF_8);

        Path second = ConfigUtil.ensureDefault(folder, log);
        assertEquals(configFile, second);
        assertEquals("strip-chat-signatures: false\n",
                Files.readString(configFile, StandardCharsets.UTF_8));
    }

    @Test
    void loadAppliesTheFile() throws IOException {
        CollectingLog log = new CollectingLog();
        Path folder = tempDir.resolve("NoChatReports");
        ConfigUtil.ensureDefault(folder, log);
        Files.writeString(folder.resolve(ConfigUtil.CONFIG_FILE_NAME),
                "verbose: true\nsafe-server-ping: false\n", StandardCharsets.UTF_8);

        MiniConfig config = ConfigUtil.load(folder, log);
        assertTrue(config.verbose());
        assertFalse(config.safeServerPing());
    }

    @Test
    void loadFallsBackToDefaultsOnFailure() {
        CollectingLog log = new CollectingLog();
        Path folder = tempDir.resolve("conflict");
        try {
            Files.createDirectories(folder);
            Files.writeString(folder.resolve(ConfigUtil.CONFIG_FILE_NAME), "not: valid",
                    StandardCharsets.UTF_8);
            Files.createFile(folder.resolve("config.yml.sub")); // noise
            Files.setPosixFilePermissions(folder.resolve(ConfigUtil.CONFIG_FILE_NAME),
                    java.nio.file.attribute.PosixFilePermissions.fromString("---------"));
        } catch (IOException ignored) {
            // permissions unsupported (Windows) - skip this scenario
        }
        MiniConfig config = ConfigUtil.load(folder, log);
        assertFalse(config.verbose());
    }
}
