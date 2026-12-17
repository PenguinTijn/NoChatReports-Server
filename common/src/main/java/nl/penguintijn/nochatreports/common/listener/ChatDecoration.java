package nl.penguintijn.nochatreports.common.listener;

import com.github.retrooper.packetevents.protocol.chat.ChatType;
import com.github.retrooper.packetevents.protocol.chat.ChatTypeDecoration;
import com.github.retrooper.packetevents.protocol.chat.message.ChatMessage_v1_19_3;
import net.kyori.adventure.text.Component;

/**
 * Server-side chat decoration for signed player chat that is relayed as an
 * unsigned system message.
 *
 * <p>Since 1.19.3 the {@code Player Chat} packet carries the bare signed text,
 * the sender's UUID and a bound chat type; the {@code <name> message}
 * decoration is applied by the client, from the chat type registry and the
 * packet's bound sender/target names. A system chat message built from the
 * bare text would therefore render with no sender name at all. PacketEvents
 * ships the vanilla chat type decorations, and
 * {@link ChatTypeDecoration#decorate(Component, ChatType.Bound)} substitutes
 * them from the packet's own bound names — enough to reproduce the
 * client-side rendering on the server side.</p>
 */
final class ChatDecoration {

    private ChatDecoration() {
    }

    /**
     * Renders a 1.19.3+ player chat message the way the recipient's client
     * would have.
     *
     * <p>Returns the decorated component when the chat type carries a
     * decoration, a literal {@code <sender> message} rendering for types
     * without one, and the bare content when even the bound sender name is
     * missing — every path stays unsigned so the message is never
     * reportable.</p>
     */
    static Component render(ChatMessage_v1_19_3 message) {
        Component content = Component.text(message.getPlainContent());
        ChatType.Bound bound = message.getChatFormatting();
        if (bound == null) {
            return content;
        }
        ChatTypeDecoration decoration =
                bound.getType() != null ? bound.getType().getChatDecoration() : null;
        if (decoration != null) {
            try {
                return decoration.decorate(content, bound);
            } catch (Throwable ignored) {
                // fall through to the literal rendering below
            }
        }
        Component sender = bound.getName();
        if (sender == null) {
            return content;
        }
        return Component.text("<").append(sender).append(Component.text("> ")).append(content);
    }
}
