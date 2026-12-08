package nl.penguintijn.nochatreports.server.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import nl.penguintijn.nochatreports.common.MiniConfig;
import nl.penguintijn.nochatreports.common.NcrLog;
import nl.penguintijn.nochatreports.server.NoChatReportsPlugin;
import nl.penguintijn.nochatreports.server.ServerPropertiesFix;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

public final class NcrCommand implements CommandExecutor, TabCompleter {

    private static final String PERMISSION = "nochatreports.admin";

    private final NoChatReportsPlugin plugin;
    private final MiniConfig config;
    private final NcrLog log;

    public NcrCommand(NoChatReportsPlugin plugin, MiniConfig config, NcrLog log) {
        this.plugin = plugin;
        this.config = config;
        this.log = log;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String action = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "status";
        switch (action) {
            case "status" -> sendStatus(sender);
            case "reload" -> {
                if (!sender.hasPermission(PERMISSION)) {
                    sender.sendMessage("You do not have permission to reload NoChatReports.");
                    return true;
                }
                plugin.reloadSettings(log);
                sender.sendMessage("NoChatReports configuration reloaded:");
                sendStatus(sender);
            }
            default -> sender.sendMessage("Usage: " + label + " <status|reload>");
        }
        return true;
    }

    private void sendStatus(CommandSender sender) {
        @SuppressWarnings("deprecation")
        String version = plugin.getDescription().getVersion();
        sender.sendMessage("NoChatReports " + version);
        sender.sendMessage("- Chat signature stripping: " + (config.stripChatSignatures()
                ? "on, chat is relayed as unsigned system messages" : "off"));
        sender.sendMessage("- Safe-server status ping: " + (config.safeServerPing()
                ? "on, adds preventsChatReports to the server list ping" : "off"));
        sender.sendMessage("- Secure-profile suppression: " + (config.suppressSecureProfile()
                ? "on, clients are not required to sign chat"
                : "off"));
        sender.sendMessage("- enforce-secure-profile (server.properties): " + ServerPropertiesFix.status());
        sender.sendMessage("- Packet engine: " + (plugin.isPacketEventsReady()
                ? "PacketEvents initialized" : "unavailable (degraded mode)"));
        sender.sendMessage("- Config: /ncr reload re-reads config.yml");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        List<String> options = new ArrayList<>();
        for (String candidate : List.of("status", "reload")) {
            if (candidate.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                options.add(candidate);
            }
        }
        return options;
    }
}
