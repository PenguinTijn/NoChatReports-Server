package nl.penguintijn.nochatreports.common.listener;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.status.server.WrapperStatusServerResponse;
import nl.penguintijn.nochatreports.common.MiniConfig;
import nl.penguintijn.nochatreports.common.NcrLog;
import nl.penguintijn.nochatreports.common.StatusJsonPatcher;

public final class SafePingListener extends PacketListenerAbstract {

    private final MiniConfig config;
    private final NcrLog log;
    private boolean warned;

    public SafePingListener(MiniConfig config, NcrLog log) {
        super(PacketListenerPriority.NORMAL);
        this.config = config;
        this.log = log;
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (!config.safeServerPing()) {
            return;
        }
        if (event.getPacketType() != PacketType.Status.Server.RESPONSE) {
            return;
        }
        try {
            WrapperStatusServerResponse response = new WrapperStatusServerResponse(event);
            String json = response.getComponentJson();
            String patched = StatusJsonPatcher.patch(json, config.desiredSecureProfileState());
            if (!patched.equals(json)) {
                response.setComponentJson(patched);
                event.markForReEncode(true);
                if (config.verbose()) {
                    log.info("Added preventsChatReports to the server list ping response of "
                            + event.getSocketAddress());
                }
            }
        } catch (Throwable failure) {
            if (!warned) {
                warned = true;
                log.warn("Could not patch the server list ping response (" + failure + "). "
                        + "No-Chat-Reports clients may not see a Safe Server status.");
            }
        }
    }
}
