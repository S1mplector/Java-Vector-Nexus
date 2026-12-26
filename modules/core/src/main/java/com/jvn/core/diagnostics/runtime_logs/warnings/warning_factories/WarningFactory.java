package com.jvn.core.diagnostics.runtime_logs.warnings.warning_factories;

import com.jvn.core.diagnostics.runtime_logs.warnings.Warning;

/** Creates warnings of one kind. */
public interface WarningFactory {
    /**
     * Returns the warning, or {@code null} if there is nothing to report, for example because it was reported
     * before.
     */
    Warning createWarning();
}