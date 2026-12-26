package com.jvn.core.diagnostics.runtime_logs.logging_strategies;

import com.jvn.core.diagnostics.runtime_logs.warnings.Warning;

/** A place to which warnings are written. */
public interface LoggingStrategy {
    /** Writes a warning. */
    void log(Warning warning);
}