package nl.penguintijn.nochatreports.common;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Shared config file handling: creates the data folder, ships the default
 * config.yml from the jar, and loads it into a {@link MiniConfig}.
 */
public final class ConfigUtil {

    public static final String CONFIG_FILE_NAME = "config.yml";
    public static final String CONFIG_RESOURCE = "/config.yml";

    private ConfigUtil() {
    }

    /**
     * Creates the data folder and the default config file if needed, and returns
     * the path of the config file.
     */
    public static Path ensureDefault(Path dataFolder, NcrLog log) throws IOException {
        Files.createDirectories(dataFolder);
        Path configFile = dataFolder.resolve(CONFIG_FILE_NAME);
        if (Files.exists(configFile)) {
            return configFile;
        }
        String defaults = defaultConfigText();
        try (InputStream resource = ConfigUtil.class.getResourceAsStream(CONFIG_RESOURCE)) {
            if (resource != null) {
                Files.copy(resource, configFile, StandardCopyOption.REPLACE_EXISTING);
            } else {
                log.warn("Could not find the default config.yml resource, writing builtin defaults instead");
                Files.writeString(configFile, defaults, StandardCharsets.UTF_8);
            }
        }
        log.info("Created a default configuration at " + configFile);
        return configFile;
    }

    /**
     * Convenience wrapper: ensures the default config exists, reads it, and
     * falls back to defaults if anything goes wrong.
     */
    public static MiniConfig load(Path dataFolder, NcrLog log) {
        try {
            Path configFile = ensureDefault(dataFolder, log);
            String contents = Files.readString(configFile, StandardCharsets.UTF_8);
            return MiniConfig.parse(contents, CONFIG_FILE_NAME, log);
        } catch (IOException failure) {
            log.warn("Could not read config.yml (" + failure + "), using builtin defaults");
            return MiniConfig.defaults();
        }
    }

    /** Builtin fallback in case the resource is somehow missing. */
    public static String defaultConfigText() {
        return "# NoChatReports\n"
                + "safe-server-ping: true\n"
                + "strip-chat-signatures: true\n"
                + "suppress-secure-profile: true\n"
                + "fix-server-properties: true\n"
                + "verbose: false\n";
    }
}
