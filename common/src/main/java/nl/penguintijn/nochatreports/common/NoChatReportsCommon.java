package nl.penguintijn.nochatreports.common;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.EventManager;
import nl.penguintijn.nochatreports.common.listener.SafePingListener;
import nl.penguintijn.nochatreports.common.listener.SecureProfileListener;
import nl.penguintijn.nochatreports.common.listener.SignatureStripListener;

/**
 * Registers the shared packet listeners on any platform that already
 * bootstrapped PacketEvents. Called from every platform main class.
 */
public final class NoChatReportsCommon {

    private NoChatReportsCommon() {
    }

    public static void install(MiniConfig config, NcrLog log) {
        if (!PacketEvents.getAPI().isInitialized()) {
            throw new IllegalStateException("PacketEvents is not initialized");
        }
        if (config.suppressVerificationToast() && config.suppressSecureProfile()) {
            log.warn("Both `suppress-verification-toast` and `suppress-secure-profile` are enabled; "
                    + "the verification-toast option takes precedence, so the join packet reports "
                    + "enforcesSecureChat=true (No-Chat-Reports clients will not show a Secure status).");
        }
        EventManager eventManager = PacketEvents.getAPI().getEventManager();
        if (config.safeServerPing()) {
            eventManager.registerListener(new SafePingListener(config, log));
        } else {
            log.info("Safe-server ping is disabled in config.yml; No-Chat-Reports clients will not see a Safe Server status.");
        }
        if (config.stripChatSignatures()) {
            eventManager.registerListener(new SignatureStripListener(config, log));
        } else {
            log.warn("Chat signature stripping is disabled in config.yml; signed chat will be relayed and chat reports stay possible!");
        }
        if (config.suppressSecureProfile()) {
            eventManager.registerListener(new SecureProfileListener(config, log));
        } else {
            log.warn("Secure-profile suppression is disabled in config.yml; No-Chat-Reports clients may mark this server as Unsafe.");
        }
        log.info("No-Chat-Reports protection is active (safe ping: " + onOff(config.safeServerPing())
                + ", signature stripping: " + onOff(config.stripChatSignatures())
                + ", secure profile: " + onOff(config.suppressSecureProfile()) + ")");
    }

    private static String onOff(boolean value) {
        return value ? "on" : "off";
    }
}
