package nl.penguintijn.nochatreports.velocity;

import com.velocitypowered.api.command.SimpleCommand;
import java.lang.reflect.Method;
import nl.penguintijn.nochatreports.common.MiniConfig;
import nl.penguintijn.nochatreports.common.NcrLog;

/**
 * `/ncrp <status|reload>` on the proxy — compact two-line feedback: one status
 * line with colored per-feature states and one clickable author line.
 *
 * <p>The proxy command is intentionally named {@code ncrp} (instead of the
 * server-side {@code ncr}): a command registered on the proxy shadows the
 * backend command of the same name, so keeping the two apart lets admins use
 * both when the plugin runs on the proxy and the backend server.</p>
 *
 * <p>Everything chat-component related goes through a reflective bridge to the
 * proxy-provided adventure copy: this module shades (and relocates) its own
 * copies of adventure and gson for PacketEvents, while the proxy's audience
 * expects the proxy-provided copies. All host class names are assembled from
 * fragments on purpose — the shadow relocation rewrites string constants in
 * our classes (even bare {@code net.kyori} fragments), so a literal here would
 * silently resolve to the plugin's own relocated copy, to which the proxy's
 * classes are not assignable. Every bridge call failure degrades to plain
 * chat or the log instead of erroring the command.</p>
 */
public final class VelocityNcrCommand implements SimpleCommand {

    static final String COMPONENT = String.join("", "net.", "kyori.adventure.text.Component");
    static final String COMPONENT_LIKE = String.join("", "net.", "kyori.adventure.text.ComponentLike");
    static final String AUDIENCE = String.join("", "net.", "kyori.adventure.audience.Audience");
    static final String TEXT_COLOR = String.join("", "net.", "kyori.adventure.text.format.TextColor");
    static final String NAMED_TEXT_COLOR = String.join("", "net.", "kyori.adventure.text.format.NamedTextColor");
    static final String CLICK_EVENT = String.join("", "net.", "kyori.adventure.text.event.ClickEvent");
    static final String CLICK_ACTION = String.join("", "net.", "kyori.adventure.text.event.ClickEvent$Action");
    static final String HOVER_EVENT = String.join("", "net.", "kyori.adventure.text.event.HoverEvent");
    // adventure 5.x moved HoverEventSource out of net.kyori.adventure.text
    static final String HOVER_EVENT_SOURCE = String.join("", "net.", "kyori.adventure.text.event.HoverEventSource");

    private static final String GITHUB_URL = "https://github.com/PenguinTijn";
    private static final String GITHUB_LABEL = "github.com/PenguinTijn";

    private final VelocityNoChatReports plugin;
    private final MiniConfig config;
    private final NcrLog log;

    public VelocityNcrCommand(VelocityNoChatReports plugin, MiniConfig config, NcrLog log) {
        this.plugin = plugin;
        this.config = config;
        this.log = log;
    }

    @Override
    public void execute(Invocation invocation) {
        String[] arguments = invocation.arguments();
        String action = arguments.length > 0 ? arguments[0].toLowerCase(java.util.Locale.ROOT) : "status";
        if (action.isEmpty() || action.equals("status")) {
            sendStatus(invocation);
            return;
        }
        if (action.equals("reload")) {
            plugin.reloadSettings();
            send(invocation, "Configuration reloaded.", "GREEN");
            return;
        }
        send(invocation, "Usage: /ncrp <status|reload>", "RED");
    }

    @Override
    public java.util.List<String> suggest(Invocation invocation) {
        return java.util.List.of("status", "reload");
    }

    private void sendStatus(Invocation invocation) {
        String compactPlain = "NoChatReports " + plugin.version() + " — signatures "
                + (config.stripChatSignatures() ? "on" : "off") + ", ping "
                + (config.safeServerPing() ? "on" : "off") + ", profile "
                + (config.suppressSecureProfile() ? "on" : "off");
        try {
            sendComponent(invocation, statusLine(), compactPlain);
        } catch (Throwable failure) {
            logBridgeFailure(failure);
            sendPlain(invocation, compactPlain);
        }
        sendAuthorLine(invocation);
        String deviations = deviations();
        if (!deviations.isEmpty()) {
            send(invocation, "off: " + deviations, "RED");
        }
    }

    /** Colored compound status line, assembled reflectively. */
    private Object statusLine() throws Exception {
        Object line = HostMessages.color(HostMessages.text("[NoChatReports] "), "AQUA");
        line = HostMessages.append(line, HostMessages.text(plugin.version() + " ", "WHITE"));
        line = HostMessages.append(line, HostMessages.text("· ", "GRAY"));
        line = HostMessages.append(line, HostMessages.state("signatures", config.stripChatSignatures()));
        line = HostMessages.append(line, HostMessages.text("· ", "GRAY"));
        line = HostMessages.append(line, HostMessages.state("ping", config.safeServerPing()));
        line = HostMessages.append(line, HostMessages.text("· ", "GRAY"));
        line = HostMessages.append(line, HostMessages.state("profile", config.suppressSecureProfile()));
        if (!plugin.isPacketEventsReady()) {
            line = HostMessages.append(line, HostMessages.text("· ", "GRAY"));
            line = HostMessages.append(line, HostMessages.state("engine", false));
        }
        return line;
    }

    private void sendAuthorLine(Invocation invocation) {
        String authorPlain = "by PenguinTijn — github.com/PenguinTijn";
        String authorHover = "Open " + GITHUB_LABEL;
        try {
            Object by = HostMessages.color(HostMessages.linkWithHover(HostMessages.text("by "), GITHUB_URL, authorHover), "GRAY");
            Object name = HostMessages.color(HostMessages.linkWithHover(HostMessages.text("PenguinTijn"), GITHUB_URL, authorHover), "AQUA");
            Object dash = HostMessages.color(HostMessages.linkWithHover(HostMessages.text(" — "), GITHUB_URL, authorHover), "DARK_GRAY");
            Object url = HostMessages.color(HostMessages.linkWithHover(HostMessages.text(GITHUB_LABEL), GITHUB_URL, authorHover), "YELLOW");
            Object author = HostMessages.append(by, name);
            author = HostMessages.append(author, dash);
            author = HostMessages.append(author, url);
            sendComponent(invocation, author, authorPlain);
        } catch (Throwable failure) {
            logBridgeFailure(failure);
            sendPlain(invocation, authorPlain);
        }
    }

    /** Reports the first bridge failure per session so chat falls back visibly, not silently. */
    private void logBridgeFailure(Throwable failure) {
        if (!bridgeFailureLogged) {
            bridgeFailureLogged = true;
            log.warn("Chat component bridge failed, falling back to plain text ("
                    + failure.getClass().getSimpleName() + ": " + failure.getMessage()
                    + "). Colors, links and hover may be missing until the adventure API drift is fixed.");
        }
    }

    private volatile boolean bridgeFailureLogged;

    private String deviations() {
        java.util.List<String> deviations = new java.util.ArrayList<>();
        if (!config.stripChatSignatures()) {
            deviations.add("signature stripping");
        }
        if (!config.safeServerPing()) {
            deviations.add("safe ping");
        }
        if (!config.suppressSecureProfile()) {
            deviations.add("secure profile");
        }
        if (!plugin.isPacketEventsReady()) {
            deviations.add("packet engine unavailable");
        }
        return String.join(" · ", deviations);
    }

    private void send(Invocation invocation, String message, String colorName) {
        try {
            if (!HostMessages.sendComponent(invocation.source(), HostMessages.text(message, colorName), message)) {
                log.info(message);
            }
        } catch (Throwable failure) {
            sendPlain(invocation, message);
        }
    }

    private void sendPlain(Invocation invocation, String message) {
        if (!HostMessages.send(invocation.source(), message)) {
            log.info(message);
        }
    }

    /** Sends a pre-built (host) component, falling back to plain chat. */
    private void sendComponent(Invocation invocation, Object component, String fallback) {
        if (!HostMessages.sendComponent(invocation.source(), component, fallback)) {
            log.info(fallback);
        }
    }

    /**
     * Reflective bridge to the proxy-provided adventure copy. Resolves the host
     * classes through parent-first delegation (this jar contains no
     * unrelocated kyori types) and never lets reflection failures bubble into
     * command execution.
     */
    static final class HostMessages {

        private HostMessages() {
        }

        /** Plain chat through {@code Audience#sendMessage(Component)}. */
        static boolean send(Object audience, String message) {
            try {
                Object component = text(message);
                return sendComponent(audience, component, message);
            } catch (Throwable unavailable) {
                return false;
            }
        }

        static boolean sendComponent(Object audience, Object component, String plainFallback) {
            try {
                Class<?> audienceClass = Class.forName(AUDIENCE);
                try {
                    audienceClass.getMethod("sendMessage", Class.forName(COMPONENT))
                            .invoke(audience, component);
                    return true;
                } catch (NoSuchMethodException legacyApi) {
                    audienceClass.getMethod("sendMessage", Class.forName(COMPONENT_LIKE))
                            .invoke(audience, component);
                    return true;
                }
            } catch (Throwable unavailable) {
                return false;
            }
        }

        static Object text(String content) throws Exception {
            Class<?> component = Class.forName(COMPONENT);
            return component.getMethod("text", String.class).invoke(null, content);
        }

        /** Colored copy — adventure components are immutable, so callers must use the return value. */
        static Object text(String content, String namedColor) throws Exception {
            return color(text(content), namedColor);
        }

        /** Returns a colored copy of the component. */
        static Object color(Object component, String namedColor) throws Exception {
            Class<?> textColor = Class.forName(TEXT_COLOR);
            Object color = Class.forName(NAMED_TEXT_COLOR)
                    .getField(namedColor.toUpperCase(java.util.Locale.ROOT))
                    .get(null);
            return component.getClass().getMethod("color", textColor).invoke(component, color);
        }

    static Object state(String name, boolean on) throws Exception {
        return text(name + (on ? " ✓ " : " ✗ "), on ? "GREEN" : "RED");
    }

        static Object append(Object base, Object child) throws Exception {
            return base.getClass()
                    .getMethod("append", Class.forName(COMPONENT_LIKE))
                    .invoke(base, child);
        }

        /** Returns a copy with an open-url click event (5.x openUrl, 4.x action factory). */
        static Object click(Object component, String url) throws Exception {
            Class<?> clickEvent = Class.forName(CLICK_EVENT);
            try {
                Object event = clickEvent.getMethod("openUrl", String.class).invoke(null, url);
                return component.getClass().getMethod("clickEvent", clickEvent).invoke(component, event);
            } catch (NoSuchMethodException legacyApi) {
                Class<?> action = Class.forName(CLICK_ACTION);
                Object openUrl = action.getField("OPEN_URL").get(null);
                Object event = clickEvent
                        .getMethod("clickEvent", action, String.class)
                        .invoke(null, openUrl, url);
                return component.getClass().getMethod("clickEvent", clickEvent).invoke(component, event);
            }
        }

        /** Best effort: returns a copy with a hover tooltip; unchanged component on failure. */
        static Object hover(Object component, String hoverText) {
            try {
                Class<?> hoverEvent = Class.forName(HOVER_EVENT);
                Object event = hoverEvent
                        .getMethod("showText", Class.forName(COMPONENT))
                        .invoke(null, text(hoverText));
                return component.getClass()
                        .getMethod("hoverEvent", Class.forName(HOVER_EVENT_SOURCE))
                        .invoke(component, event);
            } catch (Throwable ignored) {
                // no hover support on this adventure copy; the click and color still work
                return component;
            }
        }

        /** Makes the component clickable (open url) with a hover tooltip; returns the styled copy. */
        static Object linkWithHover(Object component, String url, String hoverText) throws Exception {
            return click(hover(component, hoverText), url);
        }
    }
}
