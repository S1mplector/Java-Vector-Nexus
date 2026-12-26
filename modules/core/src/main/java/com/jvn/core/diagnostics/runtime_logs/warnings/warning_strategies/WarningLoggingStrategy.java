package com.jvn.core.diagnostics.runtime_logs.warnings.warning_strategies;

import com.jvn.core.diagnostics.runtime_logs.logging_strategies.LoggingStrategy;
import com.jvn.core.diagnostics.runtime_logs.warnings.Warning;

import java.util.ArrayList;
import java.util.List;

/** Writes a warning to all of its logging strategies. */
public class WarningLoggingStrategy implements WarningStrategy {

    private final List<LoggingStrategy> loggingStrategies;

    /** Creates a strategy that writes nowhere until a logging strategy is added. */
    public WarningLoggingStrategy() {
        this.loggingStrategies = new ArrayList<>();
    }

    /** Adds a place to which warnings are written. */
    public void addLoggingStrategy(LoggingStrategy loggingStrategy) {
        loggingStrategies.add(loggingStrategy);
    }

    @Override
    public void execute(Warning warning) {
        if (loggingStrategies.isEmpty()) {
            System.err.println("[WarningLoggingStrategy] No logging strategies configured.");
            return;
        }
        for (LoggingStrategy strategy : loggingStrategies) {
            strategy.log(warning);
        }
    }
}
