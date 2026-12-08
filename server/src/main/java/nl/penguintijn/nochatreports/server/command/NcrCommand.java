package nl.penguintijn.nochatreports.server.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import nl.penguintijn.nochatreports.common.MiniConfig;
import nl.penguintijn.nochatreports.common.NcrLog;
import nl.penguintijn.nochatreports.server.NoChatReportsPlugin;
import nl.penguintijn.nochatreports.server.ServerPropertiesFix;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

/**
 * `/ncr <status|reload>` — compact two-line feedback: one status line with
 * colored per-feature states and one clickable author line.
 *
 * <p>Chat components come from the (unrelocated) BungeeCord chat API, which is
 * bundled by Spigot and Paper alike, and are delivered through
 * {@code sender.spigot().sendMessage(...)} so console and players behave the
 * same.</p>
 */
public final class NcrCommand implements CommandExecutor, TabCompleter {

    private static final String PERMISSION = "nochatreports.admin";
    private static final String GITHUB_URL = "https://github.com/PenguinTijn";
    private static final String GITHUB_LABEL = "github.com/PenguinTijn";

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
                    sender.spigot().sendMessage(error("You do not have permission to reload NoChatReports."));
                    return true;
                }
                plugin.reloadSettings(log);
                sender.spigot().sendMessage(colored("Configuration reloaded.", ChatColor.GREEN));
            }
            default -> sender.spigot().sendMessage(error("Usage: /" + label + " <status|reload>"));
        }
        return true;
    }

    private void sendStatus(CommandSender sender) {
        sender.spigot().sendMessage(statusLine());
        sender.spigot().sendMessage(authorLine());
        String deviations = deviations();
        if (!deviations.isBlank()) {
            sender.spigot().sendMessage(error("off: " + deviations));
        }
    }

    /** `[NoChatReports] 0.1.0 · signatures on · ping on · profile on` */
    private TextComponent statusLine() {
        TextComponent line = new TextComponent("");
        line.addExtra(colored("[NoChatReports] ", ChatColor.AQUA));
        line.addExtra(colored(plugin.getDescription().getVersion() + " ", ChatColor.WHITE));
        line.addExtra(colored("· ", ChatColor.GRAY));
        line.addExtra(state("signatures", config.stripChatSignatures()));
        line.addExtra(colored("· ", ChatColor.GRAY));
        line.addExtra(state("ping", config.safeServerPing()));
        line.addExtra(colored("· ", ChatColor.GRAY));
        line.addExtra(state("profile", config.suppressSecureProfile()));
        if (!plugin.isPacketEventsReady()) {
            line.addExtra(colored("· ", ChatColor.GRAY));
            line.addExtra(state("engine", false));
        }
        return line;
    }

    private TextComponent state(String name, boolean on) {
        return colored(name + (on ? " ✓ " : " ✗ "), on ? ChatColor.GREEN : ChatColor.RED);
    }

    private static TextComponent colored(String text, ChatColor color) {
        TextComponent component = new TextComponent(text);
        component.setColor(color);
        return component;
    }

    /** light gray "by", aqua name, dark gray dash, yellow URL — whole line clickable with a hover tooltip */
    private TextComponent authorLine() {
        TextComponent line = new TextComponent("");
        line.addExtra(authorPart("by ", ChatColor.GRAY));
        line.addExtra(authorPart("PenguinTijn", ChatColor.AQUA));
        line.addExtra(authorPart(" — ", ChatColor.DARK_GRAY));
        line.addExtra(authorPart(GITHUB_LABEL, ChatColor.YELLOW));
        return line;
    }

    private TextComponent authorPart(String text, ChatColor color) {
        TextComponent part = new TextComponent(text);
        part.setColor(color);
        part.setClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, GITHUB_URL));
        part.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text("Open " + GITHUB_LABEL)));
        return part;
    }

    /** Compact list of everything that is not fully active, or "" when all good. */
    private String deviations() {
        List<String> deviations = new ArrayList<>();
        if (!config.stripChatSignatures()) {
            deviations.add("signature stripping");
        }
        if (!config.safeServerPing()) {
            deviations.add("safe ping");
        }
        if (!config.suppressSecureProfile()) {
            deviations.add("secure profile");
        }
        if (!plugin.isPacketEventsReady()) {
            deviations.add("packet engine unavailable");
        }
        String propertyStatus = ServerPropertiesFix.status();
        if (!propertyStatus.startsWith("false in server.properties")
                && !propertyStatus.equals("not checked yet")) {
            deviations.add("server.properties fix (" + propertyStatus + ")");
        }
        return String.join(" · ", deviations);
    }

    private TextComponent error(String message) {
        return colored(message, ChatColor.RED);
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
