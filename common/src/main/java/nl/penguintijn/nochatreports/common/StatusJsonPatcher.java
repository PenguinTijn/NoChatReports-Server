package nl.penguintijn.nochatreports.common;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Adds the No-Chat-Reports "safe server" properties to a raw server list
 * ping (status) response:
 *
 * <ul>
 *   <li>{@code preventsChatReports: true} - enables the "Safe Server" icon in the
 *       multiplayer menu and the "Secure" status in the chat screen of
 *       No-Chat-Reports clients.</li>
 *   <li>{@code enforcesSecureChat} - synced to the effective enforcement state the
 *       login packet reports (see {@code MiniConfig#desiredSecureProfileState()}), so
 *       the server list and the in-game behavior stay consistent.</li>
 * </ul>
 *
 * The operation is idempotent and fails soft: malformed payloads are returned
 * untouched.
 */
public final class StatusJsonPatcher {

    public static final String KEY_PREVENTS_CHAT_REPORTS = "preventsChatReports";
    public static final String KEY_ENFORCES_SECURE_CHAT = "enforcesSecureChat";

    private StatusJsonPatcher() {
    }

    public static String patch(String statusJson) {
        return patch(statusJson, Boolean.FALSE);
    }

    /**
     * Adds the No-Chat-Reports properties to a raw server list ping response.
     * The {@code enforcesSecureChat} value is synced to the effective
     * enforcement state the join packet reports (true when the vanilla
     * verification toast is suppressed, false otherwise).
     */
    public static String patch(String statusJson, Boolean desiredSecureState) {
        if (statusJson == null || statusJson.isBlank()) {
            return statusJson;
        }
        JsonElement element;
        try {
            element = JsonParser.parseString(statusJson);
        } catch (RuntimeException parseFailure) {
            return statusJson;
        }
        if (!element.isJsonObject()) {
            return statusJson;
        }
        JsonObject status = element.getAsJsonObject();
        status.addProperty(KEY_PREVENTS_CHAT_REPORTS, true);
        status.addProperty(KEY_ENFORCES_SECURE_CHAT, Boolean.TRUE.equals(desiredSecureState));
        return status.toString();
    }
}
