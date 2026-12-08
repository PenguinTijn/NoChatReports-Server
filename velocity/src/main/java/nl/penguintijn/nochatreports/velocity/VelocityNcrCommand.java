package nl.penguintijn.nochatreports.velocity;

import com.velocitypowered.api.command.SimpleCommand;
import java.lang.reflect.Method;
import nl.penguintijn.nochatreports.common.MiniConfig;
import nl.penguintijn.nochatreports.common.NcrLog;

/**
 * `/ncr <status|reload>` on the proxy.
 *
 * <p>Responses are sent through the proxy's adventure {@code Audience} API via a
 * small reflective bridge: this module shades (and relocates) its own copies of
 * adventure and gson for PacketEvents, while the proxy's audience expects the
 * proxy-provided copies. Keeping the two apart avoids class identity collisions.</p>
 */
public final class VelocityNcrCommand implements SimpleCommand {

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
        send(invocation, "Usage: ncr <status|reload>");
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
        send(invocation, "- Config: ncr reload re-reads plugins/NoChatReports/config.yml");
    }

    /** Sends text through the host adventure API, falling back to the log. */
    private void send(Invocation invocation, String message) {
        if (!HostMessages.send(invocation.source(), message)) {
            log.info(message);
        }
    }

    /** Reflective bridge to the proxy-provided adventure copy. */
    private static final class HostMessages {

        private static boolean send(Object audience, String message) {
            try {
                Class<?> component = Class.forName("net.kyori.adventure.text.Component");
                Method text = component.getMethod("text", String.class);
                Object messageComponent = text.invoke(null, message);
                Class<?> audienceClass = Class.forName("net.kyori.adventure.audience.Audience");
                try {
                    Method sendMessage = audienceClass.getMethod("sendMessage", component);
                    sendMessage.invoke(audience, messageComponent);
                    return true;
                } catch (NoSuchMethodException legacyApi) {
                    Class<?> componentLike = Class.forName("net.kyori.adventure.text.ComponentLike");
                    Method sendMessage = audienceClass.getMethod("sendMessage", componentLike);
                    sendMessage.invoke(audience, messageComponent);
                    return true;
                }
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                return false;
            }
        }
    }
}
