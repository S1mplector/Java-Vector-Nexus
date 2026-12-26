package com.jvn.core.diagnostics.runtime_logs.warnings.warning_facades;

import com.jvn.core.diagnostics.runtime_logs.warnings.Warning;
import com.jvn.core.diagnostics.runtime_logs.warnings.warning_factories.WarningFactory;
import com.jvn.core.diagnostics.runtime_logs.warnings.warning_strategies.WarningStrategy;

import java.util.List;

/**
 * Manager of the warning logging process
 */
public interface WarningFacade {

    /** Sets what creates the next warning. */
    void setFactory(WarningFactory factory);

    /** Sets what is done with a new warning. */
    void setStrategy(WarningStrategy strategy);

    /**
     * Creates a warning with the factory and hands it to the strategy. Both must be set first. Nothing
     * happens if the factory returns {@code null}.
     */
    void triggerWarning();

    /** Returns an unmodifiable view of all warnings so far, oldest first. */
    List<Warning> getWarnings();
}