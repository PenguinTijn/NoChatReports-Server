package nl.penguintijn.nochatreports.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MiniConfigTest {

    private static final String SAMPLE = """
            # NoChatReports config
            safe-server-ping: true
            strip-chat-signatures: false
            suppress-secure-profile: yes
            fix-server-properties: off
            verbose: TRUE

            unknown-key: true
            this-is-not-an-entry
            broken-value: maybe
            """;

    @Test
    void defaultsEnableEverythingExceptVerbose() {
        MiniConfig config = MiniConfig.defaults();
        assertTrue(config.safeServerPing());
        assertTrue(config.stripChatSignatures());
        assertTrue(config.suppressSecureProfile());
        assertTrue(config.fixServerProperties());
        assertFalse(config.verbose());
    }

    @Test
    void parsesBooleanFormsAndIgnoresComments() {
        CollectingLog log = new CollectingLog();
        MiniConfig config = MiniConfig.parse(SAMPLE, "config.yml", log);

        assertTrue(config.safeServerPing());
        assertFalse(config.stripChatSignatures());
        assertTrue(config.suppressSecureProfile());
        assertFalse(config.fixServerProperties());
        assertTrue(config.verbose());
    }

    @Test
    void warnsAboutUnknownKeysAndBrokenLines() {
        CollectingLog log = new CollectingLog();
        MiniConfig.parse(SAMPLE, "config.yml", log);

        assertTrue(log.warn.stream().anyMatch(line -> line.contains("unknown option `unknown-key`")));
        assertTrue(log.warn.stream().anyMatch(line -> line.contains("not a key/value entry")));
        assertTrue(log.warn.stream().anyMatch(line -> line.contains("`broken-value` must be true or false")));
    }

    @Test
    void blankAndNullContentFallBackToDefaults() {
        CollectingLog log = new CollectingLog();
        assertTrue(MiniConfig.parse("", "config.yml", log).stripChatSignatures());
        assertTrue(MiniConfig.parse(null, "config.yml", log).stripChatSignatures());
        assertTrue(log.warn.isEmpty());
    }

    @Test
    void updateFromReplacesValuesOnSameInstance() {
        MiniConfig config = MiniConfig.defaults();
        MiniConfig replacement = MiniConfig.parse(SAMPLE, "config.yml", new CollectingLog());
        config.updateFrom(replacement);

        assertFalse(config.stripChatSignatures());
        assertFalse(config.fixServerProperties());
        assertTrue(config.verbose());
    }

    @Test
    void desiredSecureProfileStateWeighsTheTwoOptions() {
        // defaults: secure-profile suppression active → false
        assertTrue(Boolean.FALSE.equals(MiniConfig.defaults().desiredSecureProfileState()));
        // verification-toast option wins, even against an off secure-profile option
        assertTrue(Boolean.TRUE.equals(MiniConfig
                .parse("suppress-verification-toast: true\nsuppress-secure-profile: false\n", "config.yml", new CollectingLog())
                .desiredSecureProfileState()));
        // both off → leave untouched
        assertTrue(Boolean.TRUE.equals(MiniConfig
                .parse("suppress-verification-toast: true\nsuppress-secure-profile: true\n", "config.yml", new CollectingLog())
                .desiredSecureProfileState()));
        assertTrue(MiniConfig
                .parse("suppress-verification-toast: false\nsuppress-secure-profile: false\n", "config.yml", new CollectingLog())
                .desiredSecureProfileState() == null, "both options off leaves the flag untouched");
    }

}
