package nl.penguintijn.nochatreports.velocity;

import com.velocitypowered.api.command.SimpleCommand;
import java.lang.reflect.Method;
import nl.penguintijn.nochatreports.common.MiniConfig;
import nl.penguintijn.nochatreports.common.NcrLog;

/**
 * `/ncrp <status|reload>` on the proxy.
 *
 * <p>The proxy command is intentionally named {@code ncrp} (instead of the
 * server-side {@code ncr}): a command registered on the proxy shadows the
 * backend command of the same name, so keeping the two apart lets admins use
 * both when the plugin runs on the proxy and the backend server.</p>
 *
 * <p>Responses are sent through the proxy's adventure {@code Audience} API via
 * a small reflective bridge: this module shades (and relocates) its own copies
 * of adventure and gson for PacketEvents, while the proxy's audience expects
 * the proxy-provided copies. The host class names are assembled from fragments
 * on purpose: the shadow relocation rewrites string constants in our classes,
 * so a literal {@code net.kyori...} here would silently resolve to the
 * plugin's own relocated copy, to which the proxy's classes are not
 * assignable.</p>
 */
public final class VelocityNcrCommand implements SimpleCommand {

    /**
     * Proxy-provided adventure types, assembled from fragments so that not a
     * single constant in this class starts with the relocated `net.kyori`
     * pattern. This relocator even rewrites a bare `net.kyori` fragment
     * (observed in the shaded jar of 0.1.0), so the split point is between
     * `net.` and `kyori.…` — `String.join` stays a runtime call (javac does
     * not fold it into a single constant, which the relocator would rewrite).
     */
    static final String COMPONENT = String.join("", "net.", "kyori.adventure.text.Component");
    static final String AUDIENCE = String.join("", "net.", "kyori.adventure.audience.Audience");
    static final String COMPONENT_LIKE = String.join("", "net.", "kyori.adventure.text.ComponentLike");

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
            send(invocation, "NoChatReports configuration reloaded:");
            sendStatus(invocation);
            return;
        }
        send(invocation, "Usage: ncrp <status|reload>");
    }

    @Override
    public java.util.List<String> suggest(Invocation invocation) {
        return java.util.List.of("status", "reload");
    }

    private void sendStatus(Invocation invocation) {
        send(invocation, "NoChatReports-Velocity " + plugin.version());
        send(invocation, "- Chat signature stripping: " + (config.stripChatSignatures()
                ? "on, backend chat is relayed as unsigned system messages" : "off"));
        send(invocation, "- Safe-server status ping: " + (config.safeServerPing()
                ? "on, adds preventsChatReports to the server list ping" : "off"));
        send(invocation, "- Secure-profile suppression: " + (config.suppressSecureProfile()
                ? "on, clients are not required to sign chat" : "off"));
        send(invocation, "- Packet engine: " + (plugin.isPacketEventsReady()
                ? "PacketEvents initialized" : "unavailable (degraded mode)"));
        send(invocation, "- Config: ncrp reload re-reads plugins/NoChatReports/config.yml");
    }

    /** Sends text through the proxy adventure API, falling back to the log. */
    private void send(Invocation invocation, String message) {
        if (!HostMessages.send(invocation.source(), message)) {
            log.info(message);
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

        static boolean send(Object audience, String message) {
            try {
                Class<?> component = Class.forName(COMPONENT);
                Object messageComponent = component
                        .getMethod("text", String.class)
                        .invoke(null, message);
                Class<?> audienceClass = Class.forName(AUDIENCE);
                try {
                    audienceClass.getMethod("sendMessage", component)
                            .invoke(audience, messageComponent);
                    return true;
                } catch (NoSuchMethodException legacyApi) {
                    audienceClass
                            .getMethod("sendMessage", Class.forName(COMPONENT_LIKE))
                            .invoke(audience, messageComponent);
                    return true;
                }
            } catch (Throwable unavailable) {
                // covers reflection failures, argument/visibility problems and
                // linkage problems alike; the log fallback keeps the command working
                return false;
            }
        }
    }
}
