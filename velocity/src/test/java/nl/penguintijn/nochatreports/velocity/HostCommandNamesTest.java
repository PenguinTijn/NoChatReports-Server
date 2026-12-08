package nl.penguintijn.nochatreports.velocity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Guards the relocation-bridge contract. The Gradle shadow relocation rewrites
 * string constants in class files — including bare prefix fragments: a
 * constant starting with {@code net.kyori} (even without a trailing package
 * segment) becomes the shaded package, which would silently make reflection
 * resolve to the plugin's own shaded adventure copy, to which the proxy's
 * classes are not assignable. That is the incident behind the {@code ncrp}
 * rename. Host class names must be assembled at runtime from fragments; the
 * compiled class may not contain {@code net.kyori} in any form.
 */
class HostCommandNamesTest {

    @Test
    void resolvesToTheHostAdventureTypesWhenAssembled() {
        assertEquals("net.kyori.adventure.text.Component", VelocityNcrCommand.COMPONENT);
        assertEquals("net.kyori.adventure.text.ComponentLike", VelocityNcrCommand.COMPONENT_LIKE);
        assertEquals("net.kyori.adventure.audience.Audience", VelocityNcrCommand.AUDIENCE);
        assertEquals("net.kyori.adventure.text.format.TextColor", VelocityNcrCommand.TEXT_COLOR);
        assertEquals("net.kyori.adventure.text.format.NamedTextColor", VelocityNcrCommand.NAMED_TEXT_COLOR);
        assertEquals("net.kyori.adventure.text.event.ClickEvent", VelocityNcrCommand.CLICK_EVENT);
        assertEquals("net.kyori.adventure.text.event.ClickEvent$Action", VelocityNcrCommand.CLICK_ACTION);
        assertEquals("net.kyori.adventure.text.event.HoverEvent", VelocityNcrCommand.HOVER_EVENT);
        // adventure 5.x relocated HoverEventSource into the text.event package
        assertEquals("net.kyori.adventure.text.event.HoverEventSource", VelocityNcrCommand.HOVER_EVENT_SOURCE);
    }

    @Test
    void componentStylingSurvivesTheImmutableAdventureApi() throws Exception {
        // adventure components are immutable: color/click/hover return copies.
        // discarding those copies (previously shipped) silently drops the styling.
        Object green = VelocityNcrCommand.HostMessages.state("signatures", true);
        String rendered = String.valueOf(green);
        assertTrue(rendered.contains("✓"), rendered);
        assertTrue(rendered.toLowerCase().contains("green"), rendered);

        Object clicked = VelocityNcrCommand.HostMessages
                .click(VelocityNcrCommand.HostMessages.text("link"), "https://github.com/PenguinTijn");
        assertTrue(String.valueOf(clicked).contains("action=open_url"), String.valueOf(clicked));
    }

    @Test
    void compiledClassCarriesNoRewritableHostClassName() throws IOException {
        // runs against the unshaded build output, exactly the input the relocator sees;
        // even bare prefix fragments must be absent, because this relocator rewrites
        // any constant starting with the pattern
        Path compiled = Path.of("build", "classes", "java", "main",
                "nl", "penguintijn", "nochatreports", "velocity", "VelocityNcrCommand.class");
        byte[] classFile = Files.readAllBytes(compiled);
        String classFileText = new String(classFile, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertFalse(classFileText.contains("net.kyori"),
                "VelocityNcrCommand.class contains a `net.kyori` string; the relocator rewrites "
                        + "every constant starting with that pattern (even bare fragments). Assemble "
                        + "host class names from fragments split between `net.` and `kyori.`.");
        assertFalse(classFileText.contains("net/kyori/"),
                "VelocityNcrCommand.class contains a `net/kyori/` string; the relocator would "
                        + "rewrite it into the shaded copy.");
        assertFalse(classFileText.contains("shaded.kyori"),
                "VelocityNcrCommand.class contains a rewritten shaded name; host class names "
                        + "must not be pre-relocated in source.");
    }
}
