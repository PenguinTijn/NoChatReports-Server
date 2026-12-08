package nl.penguintijn.nochatreports.common;

/**
 * Minimal logging abstraction so the shared listeners work on every platform.
 */
public interface NcrLog {

    void info(String message);

    void warn(String message);

    void severe(String message);

    static NcrLog console(java.util.logging.Logger logger) {
        return new NcrLog() {
            @Override
            public void info(String message) {
                logger.info(message);
            }

            @Override
            public void warn(String message) {
                logger.warning(message);
            }

            @Override
            public void severe(String message) {
                logger.severe(message);
            }
        };
    }
}
