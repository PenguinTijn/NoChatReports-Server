package nl.penguintijn.nochatreports.velocity;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.PluginContainer;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import java.nio.file.Path;
import java.util.Optional;
import nl.penguintijn.nochatreports.common.ConfigUtil;
import nl.penguintijn.nochatreports.common.MiniConfig;
import nl.penguintijn.nochatreports.common.NcrLog;
import nl.penguintijn.nochatreports.common.NoChatReportsCommon;
import org.slf4j.Logger;

/**
 * Velocity 3/4 proxy plugin. Bootstraps PacketEvents during
 * {@link ProxyInitializeEvent} and terminates it on shutdown. Signature
 * stripping here relays backend chat as unsigned system chat, and the ping
 * patch covers every server list ping answer the proxy sends, no matter how
 * the backend status is passed through.
 */
@Plugin(
        id = "nochatreports",
        name = "NoChatReports",
        version = "0.1.0",
        description = "Strips chat signatures while relaying and advertises a report-safe server "
                + "to No-Chat-Reports clients.",
        authors = {"penguintijn"}
)
public final class VelocityNoChatReports {

    private final ProxyServer proxy;
    private final Logger logger;
    private final Path dataDirectory;

    private boolean packetEventsReady;
    private NcrLog log;
    private MiniConfig config;

    @Inject
    public VelocityNoChatReports(ProxyServer proxy, Logger logger, @DataDirectory Path dataDirectory) {
        this.proxy = proxy;
        this.logger = logger;
        this.dataDirectory = dataDirectory;
    }

    @Subscribe
    public void onProxyInitialization(ProxyInitializeEvent event) {
        log = NcrLog.console(java.util.logging.Logger.getLogger("NoChatReports"));
        try {
            Optional<PluginContainer> container = proxy.getPluginManager().getPlugin("nochatreports");
            if (container.isEmpty()) {
                throw new IllegalStateException("NoChatReports plugin container was not registered yet");
            }
            com.github.retrooper.packetevents.PacketEvents.setAPI(
                    io.github.retrooper.packetevents.velocity.factory.VelocityPacketEventsBuilder
                            .build(proxy, container.get(), logger, dataDirectory));
            com.github.retrooper.packetevents.PacketEvents.getAPI()
                    .getSettings()
                    .debug(false)
                    .checkForUpdates(false);
            com.github.retrooper.packetevents.PacketEvents.getAPI().load();
            com.github.retrooper.packetevents.PacketEvents.getAPI().init();
            packetEventsReady = true;
        } catch (Throwable failure) {
            logger.error("Failed to bootstrap PacketEvents; degrading: signatures will not be "
                    + "stripped and the ping stays unpatched.", failure);
        }

        config = ConfigUtil.load(dataDirectory, log);
        if (packetEventsReady) {
            try {
                NoChatReportsCommon.install(config, log);
            } catch (Throwable failure) {
                log.severe("Failed to install packet listeners (" + failure + ").");
                packetEventsReady = false;
            }
        } else {
            log.warn("PacketEvents is unavailable; the proxy cannot strip signatures this session.");
        }

        com.velocitypowered.api.command.CommandManager commands = proxy.getCommandManager();
        // `ncrp` (not `ncr`): proxy commands shadow same-named backend commands,
        // so the backend edition of this plugin keeps `/ncr` untouched.
        com.velocitypowered.api.command.CommandMeta meta = commands.metaBuilder("ncrp")
                .plugin(this)
                .build();
        commands.register(meta, new VelocityNcrCommand(this, config, log));
    }

    @Subscribe
    public void onProxyShutdown(ProxyShutdownEvent event) {
        if (packetEventsReady) {
            try {
                com.github.retrooper.packetevents.PacketEvents.getAPI().terminate();
            } catch (Throwable ignored) {
                // the proxy is shutting down anyway
            }
        }
    }

    public boolean isPacketEventsReady() {
        return packetEventsReady;
    }

    public String version() {
        return "0.1.0";
    }

    public ProxyServer proxy() {
        return proxy;
    }

    /** Reloads config.yml into the live config object shared by the listeners. */
    public void reloadSettings() {
        config.updateFrom(ConfigUtil.load(dataDirectory, log));
    }
}
