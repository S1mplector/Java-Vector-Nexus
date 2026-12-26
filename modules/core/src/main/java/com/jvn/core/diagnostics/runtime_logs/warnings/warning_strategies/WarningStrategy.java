package com.jvn.core.diagnostics.runtime_logs.warnings.warning_strategies;

import com.jvn.core.diagnostics.runtime_logs.logging_strategies.LoggingStrategy;
import com.jvn.core.diagnostics.runtime_logs.warnings.Warning;

/**
 * Follows the Strategy design pattern.
 * Different strategies for different processes
 * that the program might want to perform when a warning is created
 */
public interface WarningStrategy {
    /** Handles a warning. */
    void execute(Warning warning);
    /** Adds a place to which warnings are written. */
    void addLoggingStrategy(LoggingStrategy loggingStrategy);
}