package com.jvn.core.diagnostics.runtime_logs.warnings;

import com.jvn.core.diagnostics.runtime_logs.logging_strategies.LogCLI;
import com.jvn.core.diagnostics.runtime_logs.warnings.warning_facades.WarningFacade;
import com.jvn.core.diagnostics.runtime_logs.warnings.warning_factories.WarningFactory;
import com.jvn.core.diagnostics.runtime_logs.warnings.warning_strategies.WarningLoggingStrategy;
import com.jvn.core.diagnostics.runtime_logs.warnings.warning_strategies.WarningStrategy;

/** Passes warnings on to a {@link WarningFacade} and has them logged to the console. */
public class WarningSubscriber {

    private final WarningFacade warningFacade;

    /** Creates a subscriber that passes warnings on to a facade. */
    public WarningSubscriber(WarningFacade warningFacade) {
        this.warningFacade = warningFacade;
    }

    /** Creates the factory's warning and logs it. Nothing is logged if the factory returns no warning. */
    public void onWarningEvent(WarningFactory factory) {
        warningFacade.setFactory(factory);
        WarningStrategy warningStrategy = new WarningLoggingStrategy();
        warningStrategy.addLoggingStrategy(new LogCLI());
        warningFacade.setStrategy(warningStrategy);
        warningFacade.triggerWarning();
    }
}
