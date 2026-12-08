package nl.penguintijn.nochatreports.bungee;

import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.CommandSender;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import net.md_5.bungee.api.plugin.Command;
import nl.penguintijn.nochatreports.common.MiniConfig;

/**
 * `/ncrp <status|reload>` on the proxy — compact two-line feedback: one status
 * line with colored per-feature states and one clickable author line.
 *
 * <p>Named `ncrp` on purpose: proxy commands shadow same-named backend
 * commands, so this leaves the server-side `/ncr` of the Bukkit edition
 * reachable for backend admins.</p>
 */
public final class BungeeNcrCommand extends Command {

    private static final String GITHUB_URL = "https://github.com/PenguinTijn";
    private static final String GITHUB_LABEL = "github.com/PenguinTijn";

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
                sender.sendMessage(colored("Configuration reloaded.", ChatColor.GREEN));
            }
            default -> sender.sendMessage(colored("Usage: ncrp <status|reload>", ChatColor.RED));
        }
    }

    private void sendStatus(CommandSender sender) {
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
        sender.sendMessage(line);
        sender.sendMessage(authorLine());
        java.util.List<String> deviations = deviations();
        if (!deviations.isEmpty()) {
            sender.sendMessage(colored("off: " + String.join(" · ", deviations), ChatColor.RED));
        }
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

    private java.util.List<String> deviations() {
        java.util.List<String> deviations = new java.util.ArrayList<>();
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
        return deviations;
    }
}
