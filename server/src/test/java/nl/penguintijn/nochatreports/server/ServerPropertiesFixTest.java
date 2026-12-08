package nl.penguintijn.nochatreports.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerPropertiesFixTest {

    @TempDir
    Path tempDir;

    @Test
    void flipsTrueToFalseAndWritesBackup() throws IOException {
        Path file = tempDir.resolve("server.properties");
        Files.writeString(file, """
                #Minecraft server properties
                motd=A test server
                enforce-secure-profile=true
                online-mode=true
                """, StandardCharsets.UTF_8);

        ServerPropertiesFix.PatchResult result = ServerPropertiesFix.patchFile(file);

        assertTrue(result.changed());
        assertEquals("false", valueOf(Files.readString(file, StandardCharsets.UTF_8)));
        Path backup = file.resolveSibling("server.properties" + ServerPropertiesFix.BACKUP_SUFFIX);
        assertNotNull(result.backup());
        assertTrue(Files.readString(backup, StandardCharsets.UTF_8).contains("enforce-secure-profile=true"));
    }

    @Test
    void isIdempotentWhenAlreadyFalse() throws IOException {
        Path file = tempDir.resolve("server.properties");
        Files.writeString(file, "motd=hi\nenforce-secure-profile=false\n", StandardCharsets.UTF_8);

        ServerPropertiesFix.PatchResult result = ServerPropertiesFix.patchFile(file);

        assertFalse(result.changed());
        assertTrue(Files.list(tempDir).noneMatch(path ->
                path.getFileName().toString().endsWith(ServerPropertiesFix.BACKUP_SUFFIX)));
    }

    @Test
    void appendsTheKeyWhenMissing() throws IOException {
        Path file = tempDir.resolve("server.properties");
        Files.writeString(file, "motd=hi\nonline-mode=true\n", StandardCharsets.UTF_8);

        ServerPropertiesFix.PatchResult result = ServerPropertiesFix.patchFile(file);

        assertTrue(result.changed());
        assertFalse(result.keyWasPresent());
        assertEquals("false", valueOf(Files.readString(file, StandardCharsets.UTF_8)));
        assertTrue(Files.readString(file.resolveSibling("server.properties" + ServerPropertiesFix.BACKUP_SUFFIX),
                StandardCharsets.UTF_8).contains("motd=hi"));
    }

    @Test
    void keepsCommentsAndOtherProperties() throws IOException {
        Path file = tempDir.resolve("server.properties");
        Files.writeString(file, """
                # enforce-secure-profile (comment line must survive)
                enforce-secure-profile=TRUE
                rcon.port=25575
                """, StandardCharsets.UTF_8);

        ServerPropertiesFix.patchFile(file);

        String contents = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(contents.contains("# enforce-secure-profile (comment line must survive)"));
        assertTrue(contents.contains("rcon.port=25575"));
        assertEquals("false", valueOf(contents));
    }

    private static String valueOf(String contents) {
        return contents.lines()
                .filter(line -> line.startsWith(ServerPropertiesFix.PROPERTY + "="))
                .map(line -> line.substring(line.indexOf('=') + 1))
                .findFirst()
                .orElseThrow();
    }
}
