package com.jvn.core.diagnostics.runtime_logs.warnings;

import java.time.LocalDateTime;

/** A problem found while the game runs, with the time at which this object was created. */
public class Warning {

    private final String message;
    private final String source;
    private final LocalDateTime timestamp;

    /**
     * Creates a warning with the current time.
     *
     * @param source where the problem was found
     */
    public Warning(String message, String source) {
        this.message = message;
        this.source = source;
        this.timestamp = LocalDateTime.now();
    }

    /** Returns the text of the warning. */
    public String getMessage() {
        return message;
    }

    /** Returns where the problem was found. */
    public String getSource() {
        return source;
    }


    /** Returns when the warning was created, in local time. */
    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    @Override
    public String toString() {
        return timestamp + " | Source: " + source + " | Message: " + message;
    }
}