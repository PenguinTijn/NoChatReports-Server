package nl.penguintijn.nochatreports.bungee;

import com.github.retrooper.packetevents.PacketEvents;
import io.github.retrooper.packetevents.bungee.factory.BungeePacketEventsBuilder;
import net.md_5.bungee.api.plugin.Plugin;
import nl.penguintijn.nochatreports.common.ConfigUtil;
import nl.penguintijn.nochatreports.common.NcrLog;
import nl.penguintijn.nochatreports.common.NoChatReportsCommon;

/**
 * BungeeCord/Waterfall proxy plugin. Bootstraps PacketEvents in {@link #onLoad()},
 * installs the shared listeners in {@link #onEnable()} and tears down in
 * {@link #onDisable()}. Signature stripping here relays backend chat as unsigned
 * system chat, and the ping patch covers pings the proxy answers itself (including
 * ping passthrough of backend responses).
 */
public final class BungeeNoChatReports extends Plugin {

    private boolean packetEventsReady;
    private NcrLog log;
    private nl.penguintijn.nochatreports.common.MiniConfig config;

    @Override
    public void onLoad() {
        log = NcrLog.console(getLogger());
        try {
            PacketEvents.setAPI(BungeePacketEventsBuilder.build(this));
            PacketEvents.getAPI().getSettings().debug(false).checkForUpdates(false);
            PacketEvents.getAPI().load();
            packetEventsReady = true;
        } catch (Throwable failure) {
            log.severe("Failed to bootstrap PacketEvents (" + failure
                    + "). Degrading: signatures will not be stripped and the ping stays unpatched.");
        }
    }

    @Override
    public void onEnable() {
        config = ConfigUtil.load(getDataFolder().toPath(), log);

        if (packetEventsReady) {
            try {
                PacketEvents.getAPI().init();
                NoChatReportsCommon.install(config, log);
            } catch (Throwable failure) {
                log.severe("Failed to start PacketEvents (" + failure + "). "
                        + "Chat signature stripping and the safe ping are unavailable in this session.");
                packetEventsReady = false;
            }
        } else {
            log.warn("PacketEvents is unavailable; the proxy cannot strip signatures this session.");
        }

        getProxy().getPluginManager().registerCommand(this, new BungeeNcrCommand(this, config, log));
    }

    @Override
    public void onDisable() {
        if (packetEventsReady) {
            try {
                PacketEvents.getAPI().terminate();
            } catch (Throwable ignored) {
                // the proxy is shutting down anyway
            }
        }
    }

    public boolean isPacketEventsReady() {
        return packetEventsReady;
    }

    /** Reloads config.yml into the live config object shared by the listeners. */
    public void reloadSettings() {
        config.updateFrom(ConfigUtil.load(getDataFolder().toPath(), log));
    }
}
