package nl.penguintijn.nochatreports.common;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * A tiny, flat YAML-ish configuration model. Only boolean options are supported,
 * which is all NoChatReports needs. The parser is intentionally forgiving so that
 * hand-edited config files never break startup.
 */
public final class MiniConfig {

    public static final String KEY_SAFE_SERVER_PING = "safe-server-ping";
    public static final String KEY_STRIP_CHAT_SIGNATURES = "strip-chat-signatures";
    public static final String KEY_SUPPRESS_SECURE_PROFILE = "suppress-secure-profile";
    public static final String KEY_SUPPRESS_VERIFICATION_TOAST = "suppress-verification-toast";
    public static final String KEY_FIX_SERVER_PROPERTIES = "fix-server-properties";
    public static final String KEY_VERBOSE = "verbose";

    private static final Map<String, Boolean> DEFAULTS;

    static {
        Map<String, Boolean> defaults = new HashMap<>();
        defaults.put(KEY_SAFE_SERVER_PING, true);
        defaults.put(KEY_STRIP_CHAT_SIGNATURES, true);
        defaults.put(KEY_SUPPRESS_SECURE_PROFILE, true);
        defaults.put(KEY_SUPPRESS_VERIFICATION_TOAST, false);
        defaults.put(KEY_FIX_SERVER_PROPERTIES, true);
        defaults.put(KEY_VERBOSE, false);
        DEFAULTS = Map.copyOf(defaults);
    }

    private volatile Map<String, Boolean> values;

    private MiniConfig(Map<String, Boolean> values) {
        this.values = Map.copyOf(values);
    }

    public static MiniConfig defaults() {
        return new MiniConfig(DEFAULTS);
    }

    /**
     * Parses flat `key: value` entries. Comments starting with '#' are ignored,
     * unknown entries produce a warning, and unparsable values fall back to the
     * default instead of failing.
     */
    public static MiniConfig parse(String contents, String sourceName, NcrLog log) {
        Map<String, Boolean> values = new HashMap<>(DEFAULTS);
        if (contents == null || contents.isBlank()) {
            return new MiniConfig(values);
        }
        boolean warnedAboutUnknown = false;
        int lineNumber = 0;
        for (String rawLine : contents.split("\n", -1)) {
            lineNumber++;
            String line = stripComment(rawLine).trim();
            if (line.isEmpty()) {
                continue;
            }
            int separator = line.indexOf(':');
            if (separator <= 0) {
                log.warn(sourceName + ":" + lineNumber + " is not a key/value entry, ignoring it");
                continue;
            }
            String key = line.substring(0, separator).trim();
            Boolean value = parseBoolean(line.substring(separator + 1).trim());
            if (value == null) {
                log.warn(sourceName + ":" + lineNumber + ": `" + key + "` must be true or false, using the default instead");
                continue;
            }
            if (!DEFAULTS.containsKey(key)) {
                if (!warnedAboutUnknown) {
                    warnedAboutUnknown = true;
                    log.warn(sourceName + ":" + lineNumber + ": unknown option `" + key
                            + "`, valid options are: " + String.join(", ", new java.util.TreeSet<>(DEFAULTS.keySet())));
                }
                continue;
            }
            values.put(key, value);
        }
        return new MiniConfig(values);
    }

    public boolean safeServerPing() {
        return get(KEY_SAFE_SERVER_PING);
    }

    public boolean stripChatSignatures() {
        return get(KEY_STRIP_CHAT_SIGNATURES);
    }

    public boolean suppressSecureProfile() {
        return get(KEY_SUPPRESS_SECURE_PROFILE);
    }

    public boolean suppressVerificationToast() {
        return get(KEY_SUPPRESS_VERIFICATION_TOAST);
    }

    /** The desired enforcesSecureChat state after both options are weighted (null = leave untouched). */
    public Boolean desiredSecureProfileState() {
        if (suppressVerificationToast()) {
            return Boolean.TRUE;
        }
        if (suppressSecureProfile()) {
            return Boolean.FALSE;
        }
        return null;
    }

    public boolean fixServerProperties() {
        return get(KEY_FIX_SERVER_PROPERTIES);
    }

    public boolean verbose() {
        return get(KEY_VERBOSE);
    }

    public boolean get(String key) {
        Boolean value = values.get(key);
        return value != null ? value : Boolean.TRUE.equals(DEFAULTS.get(key));
    }

    /**
     * Replaces the active value set, keeping the same instance alive so that
     * registered packet listeners automatically pick up `reload` results.
     */
    public void updateFrom(MiniConfig other) {
        this.values = Map.copyOf(other.values);
    }

    private static String stripComment(String line) {
        int hash = line.indexOf('#');
        return hash >= 0 ? line.substring(0, hash) : line;
    }

    private static Boolean parseBoolean(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "true", "yes", "on", "enabled" -> Boolean.TRUE;
            case "false", "no", "off", "disabled" -> Boolean.FALSE;
            default -> null;
        };
    }
}
