package com.jvn.core.diagnostics.runtime_logs.warnings.warning_strategies;

import com.jvn.core.diagnostics.runtime_logs.logging_strategies.LoggingStrategy;
import com.jvn.core.diagnostics.runtime_logs.warnings.Warning;

/**
 * Decides what happens with a new warning. {@link WarningLoggingStrategy} writes it to all places that were
 * added.
 */
public interface WarningStrategy {
    /** Handles a warning. */
    void execute(Warning warning);
    /** Adds a place to which warnings are written. */
    void addLoggingStrategy(LoggingStrategy loggingStrategy);
}