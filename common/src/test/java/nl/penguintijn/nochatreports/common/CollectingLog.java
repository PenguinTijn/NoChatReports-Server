package nl.penguintijn.nochatreports.common;

import java.util.ArrayList;
import java.util.List;

/** Test helper that records all log output. */
public final class CollectingLog implements NcrLog {

    public final List<String> info = new ArrayList<>();
    public final List<String> warn = new ArrayList<>();
    public final List<String> severe = new ArrayList<>();

    @Override
    public void info(String message) {
        info.add(message);
    }

    @Override
    public void warn(String message) {
        warn.add(message);
    }

    @Override
    public void severe(String message) {
        severe.add(message);
    }
}
