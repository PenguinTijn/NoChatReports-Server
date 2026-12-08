package nl.penguintijn.nochatreports.server;

import nl.penguintijn.nochatreports.common.ConfigUtil;
import nl.penguintijn.nochatreports.common.MiniConfig;
import nl.penguintijn.nochatreports.common.NcrLog;
import nl.penguintijn.nochatreports.common.NoChatReportsCommon;
import nl.penguintijn.nochatreports.server.command.NcrCommand;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Server plugin entry point (Bukkit/Spigot/Paper/Purpur/Folia).
 *
 * <p>Bootstrap order follows PacketEvents' expectations: build the API in
 * {@link #onLoad()}, initialize it in {@link #onEnable()}, and terminate it in
 * {@link #onDisable()}. Every PacketEvents step is guarded so a failure degrades
 * to "no packet features" instead of killing the plugin.</p>
 */
public final class NoChatReportsPlugin extends JavaPlugin {

    private boolean packetEventsReady;
    private MiniConfig config;

    @Override
    public void onLoad() {
        try {
            PacketEventsBootstrap.load(this);
            packetEventsReady = true;
        } catch (Throwable failure) {
            getLogger().severe("Failed to bootstrap PacketEvents (" + failure
                    + "). Degrading: chat signatures will not be stripped and the ping stays unpatched.");
        }
    }

    @Override
    public void onEnable() {
        NcrLog log = NcrLog.console(getLogger());
        this.config = ConfigUtil.load(getDataFolder().toPath(), log);

        if (packetEventsReady) {
            try {
                NoChatReportsBootstrap.initAndInstall(config, log);
            } catch (Throwable failure) {
                log.severe("Failed to start PacketEvents (" + failure + "). "
                        + "Chat signature stripping and the safe ping are unavailable in this session.");
                packetEventsReady = false;
            }
        } else {
            log.warn("PacketEvents is unavailable; only the enforce-secure-profile fix will run.");
        }

        ServerPropertiesFix.ensure(this, config, log);

        PluginCommand command = getCommand("ncr");
        if (command != null) {
            NcrCommand executor = new NcrCommand(this, config, log);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        } else {
            log.severe("plugin.yml is missing the `ncr` command; /ncr is unavailable.");
        }
    }

    @Override
    public void onDisable() {
        if (packetEventsReady) {
            try {
                NoChatReportsBootstrap.terminate();
            } catch (Throwable ignored) {
                // the server is shutting down anyway
            }
        }
    }

    public boolean isPacketEventsReady() {
        return packetEventsReady;
    }

    public MiniConfig config() {
        return config;
    }

    /** Reloads config.yml into the live config object shared by the listeners. */
    public void reloadSettings(NcrLog log) {
        config.updateFrom(ConfigUtil.load(getDataFolder().toPath(), log));
    }

    // PacketEvents lives in nested bootstrap classes so loading its types is
    // deferred; the plugin still runs in degraded mode if they fail to link.

    private static final class PacketEventsBootstrap {
        static void load(Object plugin) {
            com.github.retrooper.packetevents.PacketEvents.setAPI(
                    io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder
                            .build((org.bukkit.plugin.Plugin) plugin));
            com.github.retrooper.packetevents.PacketEvents.getAPI()
                    .getSettings()
                    .debug(false)
                    .checkForUpdates(false);
            com.github.retrooper.packetevents.PacketEvents.getAPI().load();
        }
    }

    private static final class NoChatReportsBootstrap {
        static void initAndInstall(MiniConfig config, NcrLog log) {
            com.github.retrooper.packetevents.PacketEvents.getAPI().init();
            NoChatReportsCommon.install(config, log);
        }

        static void terminate() {
            com.github.retrooper.packetevents.PacketEvents.getAPI().terminate();
        }
    }
}
