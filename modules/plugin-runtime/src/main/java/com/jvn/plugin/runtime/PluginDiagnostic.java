package com.jvn.plugin.runtime;

/**
 * One event or problem recorded while the host found, started or stopped plugins.
 *
 * @param severity how serious it is
 * @param pluginId the plugin concerned, or an empty string when it isn't known
 * @param code short, stable identifier of the kind of event, such as {@code dependency-missing}
 * @param message description for people
 * @param cause the underlying exception, or {@code null}
 */
public record PluginDiagnostic(Severity severity, String pluginId, String code, String message, Throwable cause) {
  /** How serious a diagnostic is. */
  public enum Severity { INFO, WARNING, ERROR }

  /** Replaces a {@code null} plugin id, code or message with an empty string. */
  public PluginDiagnostic {
    pluginId = pluginId == null ? "" : pluginId;
    code = code == null ? "" : code;
    message = message == null ? "" : message;
  }
}
