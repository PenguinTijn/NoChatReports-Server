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
 * {@code false}. This is the second requirement from the No-Chat-Reports
 * "How to Get Safe Server Status" documentation: clients are not required to
 * send signed messages, and No-Chat-Reports does not flag the server as
 * *Unsafe*. On proxies this also covers pass-through of the backend's login
 * packet.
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
        if (!config.suppressSecureProfile()) {
            return;
        }
        if (event.getPacketType() != PacketType.Play.Server.JOIN_GAME) {
            return;
        }
        try {
            WrapperPlayServerJoinGame wrapper = new WrapperPlayServerJoinGame(event);
            if (wrapper.isEnforcesSecureChat()) {
                wrapper.setEnforcesSecureChat(false);
                event.markForReEncode(true);
                if (config.verbose()) {
                    log.info("Rewrote enforcesSecureChat to false in the login packet of "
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
