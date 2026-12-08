package nl.penguintijn.nochatreports.server;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import nl.penguintijn.nochatreports.common.MiniConfig;
import nl.penguintijn.nochatreports.common.NcrLog;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

/**
 * The server-side part of "suppress enforce-secure-profile":
 *
 * <ul>
 *   <li>patches {@code enforce-secure-profile=false} into {@code server.properties}
 *       (with a one-time backup), so the vanilla server stops requiring signed
 *       messages and stops kicking clients without profile keys (offline mode,
 *       Geyser, and similar setups);</li>
 *   <li>tries to apply the same change to the running server via reflection, so a
 *       restart is not strictly required.</li>
 * </ul>
 *
 * The live reflection is best-effort across server versions; the file patch is the
 * durable guarantee and the login-packet rewrite in the common listeners covers
 * what No-Chat-Reports clients observe immediately.
 */
public final class ServerPropertiesFix {

    public static final String PROPERTY = "enforce-secure-profile";
    public static final String BACKUP_SUFFIX = ".ncr-backup";

    private static volatile String lastStatus = "not checked yet";

    private ServerPropertiesFix() {
    }

    /** Simple description of what the file patch did. */
    public record PatchResult(boolean changed, boolean keyWasPresent, Path backup) {
    }

    public static void ensure(Plugin context, MiniConfig config, NcrLog log) {
        if (!config.fixServerProperties()) {
            lastStatus = "disabled in config.yml";
            log.info("The enforce-secure-profile fix is disabled in config.yml; set `"
                    + PROPERTY + "=false` in server.properties yourself for full No-Chat-Reports support.");
            return;
        }
        Path propertiesFile = Path.of("server.properties");
        try {
            PatchResult result = patchFile(propertiesFile);
            if (result.backup() != null) {
                log.info("Stored a backup of the original server.properties at " + result.backup());
            }
            if (result.changed()) {
                lastStatus = "false in server.properties; restart recommended";
                log.info("Set " + PROPERTY + "=false in " + propertiesFile.toAbsolutePath()
                        + ". A restart applies it to the vanilla server itself; chat packets are already rewritten live.");
            } else {
                lastStatus = "false in server.properties";
                log.info(PROPERTY + " is already disabled in " + propertiesFile.toAbsolutePath() + ".");
            }
        } catch (IOException failure) {
            lastStatus = "could not patch server.properties (" + failure.getMessage() + ")";
            log.warn("Could not patch server.properties: " + failure);
            log.warn("For full No-Chat-Reports support, set `" + PROPERTY + "=false` in server.properties manually.");
        }
        attemptLiveFlip(log);
    }

    public static String status() {
        return lastStatus;
    }

    /**
     * Pure file operation, safe to run from tests: ensures the property exists and
     * equals {@code false}, creating a backup of the original file on change.
     */
    static PatchResult patchFile(Path propertiesFile) throws IOException {
        List<String> lines = new ArrayList<>();
        if (Files.exists(propertiesFile)) {
            lines.addAll(Files.readAllLines(propertiesFile, StandardCharsets.UTF_8));
        }
        String falseLine = PROPERTY + "=false";
        int keyIndex = -1;
        for (int i = 0; i < lines.size(); i++) {
            String trimmed = lines.get(i).trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            int equals = trimmed.indexOf('=');
            if (equals <= 0) {
                continue;
            }
            if (PROPERTY.equalsIgnoreCase(trimmed.substring(0, equals).trim())) {
                keyIndex = i;
                String value = trimmed.substring(equals + 1).trim().toLowerCase(Locale.ROOT);
                if (value.equals("false")) {
                    return new PatchResult(false, true, null);
                }
                lines.set(i, falseLine);
                break;
            }
        }
        boolean changed = keyIndex >= 0;
        if (keyIndex < 0) {
            if (!lines.isEmpty() && !lines.get(lines.size() - 1).isEmpty()) {
                lines.add("");
            }
            lines.add(falseLine);
            changed = true;
        }
        if (!changed) {
            return new PatchResult(false, true, null);
        }
        Path backup = propertiesFile
                .resolveSibling(propertiesFile.getFileName().toString() + BACKUP_SUFFIX);
        if (Files.exists(propertiesFile) && !Files.exists(backup)) {
            Files.copy(propertiesFile, backup, StandardCopyOption.REPLACE_EXISTING);
        }
        Files.write(propertiesFile, lines, StandardCharsets.UTF_8);
        return new PatchResult(true, keyIndex >= 0, backup);
    }

    /**
     * Best-effort reflection into the dedicated server to flip
     * {@code enforceSecureProfile} without a restart. Never fatal.
     */
    private static void attemptLiveFlip(NcrLog log) {
        try {
            Object bukkitServer = Bukkit.getServer();
            Object nmsServer = bukkitServer.getClass().getMethod("getServer").invoke(bukkitServer);
            if (flipBooleanChain(nmsServer, 0)) {
                lastStatus += "; live fix applied";
                log.info("Disabled " + PROPERTY + " on the running server as well.");
            } else {
                log.info("The running server does not expose a togglable " + PROPERTY
                        + " flag; the server.properties change applies after a restart.");
            }
        } catch (Throwable failure) {
            log.info("Live " + PROPERTY + " fix unavailable (" + failure.getClass().getSimpleName()
                    + "); the server.properties change applies after a restart.");
        }
    }

    private static boolean flipBooleanChain(Object holder, int depth) {
        if (holder == null || depth > 2) {
            return false;
        }
        boolean flipped = false;
        for (Class<?> type = holder.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                if (field.getType() == boolean.class) {
                    if (field.getName().contains("enforceSecureProfile")) {
                        flipped |= setBoolean(holder, field, false);
                    }
                    continue;
                }
                if (depth < 2 && field.getType().getName().toLowerCase(Locale.ROOT).contains("properties")) {
                    try {
                        field.setAccessible(true);
                        flipped |= flipBooleanChain(field.get(holder), depth + 1);
                    } catch (ReflectiveOperationException ignored) {
                        // different server layout; the file patch still covers the restart case
                    }
                }
            }
        }
        return flipped;
    }

    private static boolean setBoolean(Object holder, Field field, boolean value) {
        try {
            field.setAccessible(true);
            field.setBoolean(holder, value);
            return true;
        } catch (Exception permissionDenied) {
            // final fields need sun.misc.Unsafe on modern JDKs
            try {
                Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
                unsafeField.setAccessible(true);
                sun.misc.Unsafe unsafe = (sun.misc.Unsafe) unsafeField.get(null);
                long offset = unsafe.objectFieldOffset(field);
                unsafe.putBoolean(holder, offset, value);
                return true;
            } catch (Throwable alsoFailed) {
                return false;
            }
        }
    }
}
