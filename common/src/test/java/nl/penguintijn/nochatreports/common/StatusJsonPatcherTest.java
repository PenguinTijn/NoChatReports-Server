package nl.penguintijn.nochatreports.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class StatusJsonPatcherTest {

    private static final String VANILLA_PING = """
            {
              "version": {"name": "26.3", "protocol": 7712},
              "players": {"max": 100, "online": 7},
              "description": {"text": "FlareNet"},
              "enforcesSecureChat": true
            }""";

    @Test
    void addsPreventsChatReportsAndSyncsEnforcement() {
        String patched = StatusJsonPatcher.patch(VANILLA_PING);
        JsonObject status = JsonParser.parseString(patched).getAsJsonObject();

        assertTrue(status.get("preventsChatReports").getAsBoolean());
        assertFalse(status.get("enforcesSecureChat").getAsBoolean());
        assertEquals(7, status.getAsJsonObject("players").get("online").getAsInt());
        assertEquals(7712, status.getAsJsonObject("version").get("protocol").getAsInt());
    }

    @Test
    void isIdempotent() {
        String once = StatusJsonPatcher.patch(VANILLA_PING);
        String twice = StatusJsonPatcher.patch(once);
        assertEquals(twice, once);
    }

    @Test
    void keepsUnknownKeysAndObjectsIntact() {
        String patched = StatusJsonPatcher.patch(VANILLA_PING);
        JsonObject status = JsonParser.parseString(patched).getAsJsonObject();
        assertEquals("FlareNet", status.getAsJsonObject("description").get("text").getAsString());
    }

    @Test
    void addsEnforcesSecureChatWhenMissing() {
        String patched = StatusJsonPatcher.patch("""
                {"version": {"name": "1.19.2", "protocol": 760}, "players": {"max": 10, "online": 0}}""");
        JsonObject status = JsonParser.parseString(patched).getAsJsonObject();
        // the single-arg overload syncs the flag to the pre-toast state (false)
        assertFalse(status.get("enforcesSecureChat").getAsBoolean());
        assertTrue(status.get("preventsChatReports").getAsBoolean());
    }

    @Test
    void syncsEnforcesSecureChatToTheDesiredState() {
        String patched = StatusJsonPatcher.patch(VANILLA_PING, Boolean.TRUE);
        JsonObject status = JsonParser.parseString(patched).getAsJsonObject();
        assertTrue(status.get("enforcesSecureChat").getAsBoolean());
        assertTrue(status.get("preventsChatReports").getAsBoolean());
    }

    @Test
    void passthroughForNonJsonAndNonObjects() {
        assertSame("{", StatusJsonPatcher.patch("{"));
        assertSame("[]", StatusJsonPatcher.patch("[]"));
        assertSame("\"text\"", StatusJsonPatcher.patch("\"text\""));
        assertSame(null, StatusJsonPatcher.patch(null));
        assertSame("   ", StatusJsonPatcher.patch("   "));
    }
}
