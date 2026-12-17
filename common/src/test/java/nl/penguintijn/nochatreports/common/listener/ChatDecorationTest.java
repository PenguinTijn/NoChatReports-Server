package nl.penguintijn.nochatreports.common.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.EventManager;
import com.github.retrooper.packetevents.injector.ChannelInjector;
import com.github.retrooper.packetevents.manager.player.PlayerManager;
import com.github.retrooper.packetevents.manager.protocol.ProtocolManager;
import com.github.retrooper.packetevents.manager.server.ServerManager;
import com.github.retrooper.packetevents.netty.NettyManager;
import com.github.retrooper.packetevents.protocol.chat.ChatType;
import com.github.retrooper.packetevents.protocol.chat.ChatTypes;
import com.github.retrooper.packetevents.protocol.chat.LastSeenMessages;
import com.github.retrooper.packetevents.protocol.chat.StaticChatType;
import com.github.retrooper.packetevents.protocol.chat.filter.FilterMask;
import com.github.retrooper.packetevents.protocol.chat.message.ChatMessage_v1_19_3;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.settings.PacketEventsSettings;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ChatDecorationTest {

    @BeforeAll
    static void stubPacketEventsSettings() {
        // PacketEvents loads its bundled registry mappings through
        // PacketEvents.getAPI().getSettings().resourceProvider(); a settings-only
        // stub is enough to let ChatTypes' static init finish on a plain JVM.
        if (PacketEvents.getAPI() != null) {
            return;
        }
        PacketEvents.setAPI(new PacketEventsAPI<PacketEventsSettings>() {
            @Override
            public boolean isLoaded() {
                return true;
            }

            @Override
            public void init() {
            }

            @Override
            public boolean isInitialized() {
                return true;
            }

            @Override
            public boolean isTerminated() {
                return false;
            }

            @Override
            public PacketEventsSettings getPlugin() {
                return null;
            }

            @Override
            public ServerManager getServerManager() {
                return null;
            }

            @Override
            public ProtocolManager getProtocolManager() {
                return null;
            }

            @Override
            public PlayerManager getPlayerManager() {
                return null;
            }

            @Override
            public NettyManager getNettyManager() {
                return null;
            }

            @Override
            public ChannelInjector getInjector() {
                return null;
            }
        });
    }

    private static ChatMessage_v1_19_3 message(String text, ChatType.Bound bound) {
        return new ChatMessage_v1_19_3(UUID.randomUUID(), 0, new byte[0], text,
                Instant.EPOCH, 0L, new LastSeenMessages.Packed(List.of()), null,
                FilterMask.PASS_THROUGH, bound);
    }

    /** The bundled adventure has no plain-text serializer; walk the tree. */
    private static String plain(Component component) {
        StringBuilder out = new StringBuilder();
        if (component instanceof TextComponent text) {
            out.append(text.content());
        }
        for (Component child : component.children()) {
            out.append(plain(child));
        }
        return out.toString();
    }

    @Test
    void resolvesRegistryTypesByVanillaId() {
        // the listener's packet reads resolve chat types by wire id; these must
        // be the decorated vanilla types PacketEvents ships
        assertSame(ChatTypes.CHAT, ChatTypes.getById(ClientVersion.V_1_19_3, 0));
        assertSame(ChatTypes.SAY_COMMAND, ChatTypes.getById(ClientVersion.V_1_19_3, 1));
        assertSame(ChatTypes.MSG_COMMAND_INCOMING, ChatTypes.getById(ClientVersion.V_1_19_3, 2));
        assertSame(ChatTypes.MSG_COMMAND_OUTGOING, ChatTypes.getById(ClientVersion.V_1_19_3, 3));
        assertSame(ChatTypes.TEAM_MSG_COMMAND_INCOMING, ChatTypes.getById(ClientVersion.V_1_19_3, 4));
        assertSame(ChatTypes.TEAM_MSG_COMMAND_OUTGOING, ChatTypes.getById(ClientVersion.V_1_19_3, 5));
    }

    @Test
    void rendersDefaultChatWithSenderName() {
        ChatType.Bound bound = new ChatType.Bound(ChatTypes.CHAT, Component.text("Steve"), null);

        Component rendered = ChatDecoration.render(message("hello", bound));

        assertTrue(rendered instanceof TranslatableComponent,
                "expected a translatable decoration, got " + rendered);
        TranslatableComponent translatable = (TranslatableComponent) rendered;
        assertEquals("chat.type.text", translatable.key());
        assertEquals(2, translatable.args().size());
        assertEquals("Steve", plain(translatable.args().get(0)));
        assertEquals("hello", plain(translatable.args().get(1)));
    }

    @Test
    void keepsDirectMessageFormatting() {
        ChatType.Bound bound = new ChatType.Bound(
                ChatTypes.MSG_COMMAND_INCOMING, Component.text("Steve"), Component.text("Bob"));

        Component rendered = ChatDecoration.render(message("psst", bound));

        assertTrue(rendered instanceof TranslatableComponent,
                "expected a translatable decoration, got " + rendered);
        TranslatableComponent translatable = (TranslatableComponent) rendered;
        assertEquals("commands.message.display.incoming", translatable.key());
        assertEquals("Steve", plain(translatable.args().get(0)));
        assertEquals("psst", plain(translatable.args().get(1)));
        assertEquals(NamedTextColor.GRAY, rendered.style().color());
        assertEquals(TextDecoration.State.TRUE, rendered.style().decoration(TextDecoration.ITALIC));
    }

    @Test
    void fallsBackToLiteralRenderingWithoutDecoration() {
        // a chat type unknown to PacketEvents ships no decoration
        ChatType.Bound bound = new ChatType.Bound(new StaticChatType(null, null),
                Component.text("Steve"), null);

        Component rendered = ChatDecoration.render(message("hello", bound));

        assertEquals("<Steve> hello", plain(rendered));
    }

    @Test
    void relaysBareContentWhenSenderAndDecorationUnknown() {
        ChatType.Bound bound = new ChatType.Bound(new StaticChatType(null, null), null, null);

        Component rendered = ChatDecoration.render(message("hello", bound));

        assertEquals("hello", plain(rendered));
    }
}
