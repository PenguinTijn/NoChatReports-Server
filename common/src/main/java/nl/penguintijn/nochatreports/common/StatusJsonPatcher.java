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
 *   <li>{@code enforcesSecureChat: false} - kept in sync with the enforcement state
 *       NoChatReports rewrites in the login packet, so clients that preview
 *       enforcement are consistent.</li>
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
        status.addProperty(KEY_ENFORCES_SECURE_CHAT, false);
        return status.toString();
    }
}
