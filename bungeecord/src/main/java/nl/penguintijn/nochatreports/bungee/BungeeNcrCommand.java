package nl.penguintijn.nochatreports.bungee;

import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.CommandSender;
import net.md_5.bungee.api.plugin.Command;
import nl.penguintijn.nochatreports.common.MiniConfig;

/**
 * `/ncrp <status|reload>` on the proxy.
 *
 * <p>Named `ncrp` on purpose: proxy commands shadow same-named backend
 * commands, so this leaves the server-side `/ncr` of the Bukkit edition
 * reachable for backend admins.</p>
 */
public final class BungeeNcrCommand extends Command {

    private final BungeeNoChatReports plugin;
    private final MiniConfig config;
    private final nl.penguintijn.nochatreports.common.NcrLog log;

    public BungeeNcrCommand(BungeeNoChatReports plugin, MiniConfig config, nl.penguintijn.nochatreports.common.NcrLog log) {
        super("ncrp");
        this.plugin = plugin;
        this.config = config;
        this.log = log;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        String action = args.length > 0 ? args[0].toLowerCase(java.util.Locale.ROOT) : "status";
        switch (action) {
            case "status" -> sendStatus(sender);
            case "reload" -> {
                plugin.reloadSettings();
                sender.sendMessage(ChatColor.GREEN + "NoChatReports configuration reloaded:");
                sendStatus(sender);
            }
            default -> sender.sendMessage("Usage: ncrp <status|reload>");
        }
    }

    private void sendStatus(CommandSender sender) {
        sender.sendMessage(ChatColor.AQUA + "NoChatReports-Bungee " + plugin.getDescription().getVersion());
        sender.sendMessage(ChatColor.AQUA + "- Chat signature stripping: " + (config.stripChatSignatures()
                ? "on, backend chat is relayed as unsigned system messages" : "off"));
        sender.sendMessage(ChatColor.AQUA + "- Safe-server status ping: " + (config.safeServerPing()
                ? "on, adds preventsChatReports to the server list ping" : "off"));
        sender.sendMessage(ChatColor.AQUA + "- Secure-profile suppression: " + (config.suppressSecureProfile()
                ? "on, clients are not required to sign chat" : "off"));
        sender.sendMessage(ChatColor.AQUA + "- Packet engine: " + (plugin.isPacketEventsReady()
                ? "PacketEvents initialized" : "unavailable (degraded mode)"));
        sender.sendMessage(ChatColor.AQUA + "- Config: ncrp reload re-reads plugins/NoChatReports/config.yml");
    }
}
