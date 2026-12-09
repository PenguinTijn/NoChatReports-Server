package nl.penguintijn.nochatreports.common.listener;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerJoinGame;
import nl.penguintijn.nochatreports.common.MiniConfig;
import nl.penguintijn.nochatreports.common.NcrLog;

/**
 * Rewrites the "Enforces Secure Chat" flag of the login (join game) packet to
 * the state the configuration asks for:
 *
 * <ul>
 *   <li>{@code suppress-verification-toast: true} → {@code true}: vanilla clients
 *       no longer show the "Chat messages can't be verified" toast. Trade-off:
 *       No-Chat-Reports clients treat the server as demanding signatures and will
 *       not show the "Secure" status for as long as this is enabled.</li>
 *   <li>{@code suppress-secure-profile: true} → {@code false}: No-Chat-Reports
 *       clients stay happy and keyless clients are not discouraged.</li>
 * </ul>
 *
 * The toast option takes precedence over the secure-profile option (both set
 * → the join packet reports {@code true}); the shared install code warns about
 * that combination. On proxies this also covers pass-through of the backend's
 * join packet.
 */
public final class SecureProfileListener extends PacketListenerAbstract {

    private final MiniConfig config;
    private final NcrLog log;
    private boolean warned;

    public SecureProfileListener(MiniConfig config, NcrLog log) {
        super(PacketListenerPriority.NORMAL);
        this.config = config;
        this.log = log;
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        Boolean desired = config.desiredSecureProfileState();
        if (desired == null) {
            return;
        }
        if (event.getPacketType() != PacketType.Play.Server.JOIN_GAME) {
            return;
        }
        try {
            WrapperPlayServerJoinGame wrapper = new WrapperPlayServerJoinGame(event);
            if (wrapper.isEnforcesSecureChat() != desired.booleanValue()) {
                wrapper.setEnforcesSecureChat(desired.booleanValue());
                event.markForReEncode(true);
                if (config.verbose()) {
                    log.info("Rewrote enforcesSecureChat to " + desired + " in the login packet of "
                            + (event.getUser() != null ? event.getUser().getName() : "a player"));
                }
            }
        } catch (Throwable failure) {
            if (!warned) {
                warned = true;
                log.warn("Could not rewrite the enforcesSecureChat flag (" + failure + ").");
            }
        }
    }
}
