package nl.penguintijn.nochatreports.common.listener;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.chat.message.ChatMessage;
import com.github.retrooper.packetevents.protocol.chat.message.ChatMessage_v1_19_1;
import com.github.retrooper.packetevents.protocol.chat.message.ChatMessage_v1_19_3;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerChatMessage;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import nl.penguintijn.nochatreports.common.MiniConfig;
import nl.penguintijn.nochatreports.common.NcrLog;

/**
 * Removes chat signatures before player chat reaches any recipient.
 *
 * <p>Signed player messages ({@code Player Chat Message} packets, Minecraft
 * 1.19.1+) are cancelled and re-sent as unsigned system chat, which is exactly
 * how No-Chat-Reports itself makes chat unreportable. Message text and
 * formatting are preserved; only the proof-of-authority (signature, header
 * chain and prior-message tracking) is dropped. On 1.19.3+ the sender name is
 * re-applied server-side by {@link ChatDecoration}: the {@code Player Chat}
 * packet carries the undecorated text, so a system message built from it
 * alone would render with no sender name at all. The separate player chat
 * header packets used on 1.19.1/1.19.2 are cancelled as well.</p>
 */
public final class SignatureStripListener extends PacketListenerAbstract {

    private final MiniConfig config;
    private final NcrLog log;
    private boolean warnedContent;
    private boolean warnedConversion;

    public SignatureStripListener(MiniConfig config, NcrLog log) {
        super(PacketListenerPriority.HIGH);
        this.config = config;
        this.log = log;
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (!config.stripChatSignatures()) {
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.PLAYER_CHAT_HEADER) {
            event.setCancelled(true);
            if (config.verbose()) {
                log.info("Dropped a player chat header for " + describe(event));
            }
            return;
        }
        if (event.getPacketType() != PacketType.Play.Server.CHAT_MESSAGE) {
            return;
        }
        try {
            WrapperPlayServerChatMessage wrapper = new WrapperPlayServerChatMessage(event);
            ChatMessage message = wrapper.getMessage();
            if (message == null) {
                return;
            }
            Component rendered = renderedContent(message);
            if (rendered == null) {
                if (!warnedContent) {
                    warnedContent = true;
                    log.warn("Received a player chat message without renderable content; "
                            + "this message is relayed as-is and stays signed.");
                }
                return;
            }
            event.setCancelled(true);
            event.getUser().sendPacketSilently(new WrapperPlayServerSystemChatMessage(false, rendered));
            if (config.verbose()) {
                log.info("Relayed player chat as an unsigned system message to " + describe(event));
            }
        } catch (Throwable failure) {
            if (!warnedConversion) {
                warnedConversion = true;
                log.warn("Could not convert a signed chat message into an unsigned system message ("
                        + failure + "). Signed chat may appear for this message.");
            }
        }
    }

    /**
     * Picks the component the client would have rendered: server-modified
     * ("unsigned") content wins, otherwise the plain (already formatted)
     * chat content is used. On 1.19.3+ an unmodified message has no rendered
     * content in the packet at all — only the bare text — so the decoration
     * (sender name and chat-type formatting) is applied server-side by
     * {@link ChatDecoration} before the conversion to system chat.
     */
    private static Component renderedContent(ChatMessage message) {
        if (message instanceof ChatMessage_v1_19_1 legacy) {
            Component unsigned = legacy.getUnsignedChatContent();
            return unsigned != null ? unsigned : legacy.getChatContent();
        }
        if (message instanceof ChatMessage_v1_19_3 modern) {
            Optional<Component> unsigned = modern.getUnsignedChatContent();
            return unsigned.orElseGet(() -> ChatDecoration.render(modern));
        }
        return message.getChatContent();
    }

    private static String describe(PacketSendEvent event) {
        return event.getUser() != null ? event.getUser().getName() : event.getSocketAddress().toString();
    }
}
