package com.jvn.core.diagnostics;

import com.jvn.core.diagnostics.runtime_logs.warnings.Warning;
import com.jvn.core.diagnostics.runtime_logs.warnings.WarningSubscriber;
import com.jvn.core.diagnostics.runtime_logs.warnings.warning_facades.WarningFacade;
import com.jvn.core.diagnostics.runtime_logs.warnings.warning_facades.WarningManager;
import com.jvn.core.diagnostics.runtime_logs.warnings.warning_factories.UnknownExpressionWarningFactory;
import com.jvn.core.diagnostics.runtime_logs.warnings.warning_strategies.WarningLoggingStrategy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class RuntimeLogsTest {

    @Test
    public void aWarningReachesEveryLogOnce() {
        List<Warning> first = new ArrayList<>();
        List<Warning> second = new ArrayList<>();
        WarningLoggingStrategy strategy = new WarningLoggingStrategy();
        strategy.addLoggingStrategy(first::add);
        strategy.addLoggingStrategy(second::add);
        WarningFacade warningManager = new WarningManager();
        warningManager.setStrategy(strategy);
        warningManager.setFactory(warningFor("LOGGED"));

        warningManager.triggerWarning();
        warningManager.triggerWarning();

        assertEquals(1, first.size());
        assertEquals(first, second);
        assertEquals("Unit Test", first.get(0).getSource());
        assertTrue(first.get(0).getMessage().contains("\"LOGGED\" for character \"TEST_CHARACTER\" at line 12"),
            first.get(0).getMessage());
    }

    @Test
    public void theSubscriberReportsAWarningThatRepeatsOnlyOnce() {
        WarningFacade warningManager = new WarningManager();
        WarningSubscriber subscriber = new WarningSubscriber(warningManager);

        subscriber.onWarningEvent(warningFor("REPEATED"));
        subscriber.onWarningEvent(warningFor("REPEATED"));

        assertEquals(1, warningManager.getWarnings().size());
    }

    private static UnknownExpressionWarningFactory warningFor(String expression) {
        return UnknownExpressionWarningFactory.getInstance(
            "TEST_CHARACTER", expression, "Unit Test", 12, "show TEST_CHARACTER pos " + expression);
    }
}
