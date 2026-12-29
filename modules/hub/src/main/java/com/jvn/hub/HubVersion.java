package com.jvn.hub;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.Locale;
import java.util.Properties;

/**
 * The version that this Hub was built from, and how versions are shown.
 *
 * <p>Gradle writes the version into a resource of the program. A Hub that runs from source code shows a note
 * next to it, because its version number says little about the code that is really running.
 */
final class HubVersion {
  private HubVersion() {}

  /** Resolved at class-init time from a Gradle-generated resource. */
  static final String VERSION = readVersion();

  /** Reads the version from the build's resource, or returns {@code dev}. */
  static String readVersion() {
    try (InputStream in = HubVersion.class.getResourceAsStream("/com/jvn/hub/version.properties")) {
      if (in != null) {
        Properties props = new Properties();
        props.load(in);
        String v = props.getProperty("version");
        if (v != null && !v.isBlank()) return v.trim();
      }
    } catch (IOException ignored) {
            // reason: I/O failure on best-effort save/load; in-memory state remains valid
      // fall through
    }
    return "dev";
  }

  /** Returns the version as HTML with a note if the Hub runs from source, otherwise as plain text. */
  static String formatVersionLabel(String rawVersion) {
    String version = displayVersionLabel(rawVersion);
    if (!isRunningFromSource()) return version;
    return "<html>" + version
        + "<br><span style='color:#ff9933;font-size:9px;font-weight:normal'>Running from source</span></html>";
  }

  /** Returns a version such as {@code v1.2.0 Beta}. A blank or development version is replaced by the Hub's own. */
  static String displayVersionLabel(String rawVersion) {
    String raw = rawVersion == null ? "" : rawVersion.trim();
    if (raw.isBlank() || raw.equalsIgnoreCase("dev") || raw.equalsIgnoreCase("vdev")) {
      return "v" + VERSION;
    }

    String version = raw.startsWith("v") || raw.startsWith("V") ? raw.substring(1) : raw;
    String lower = version.toLowerCase(Locale.ROOT);
    String maturity = null;
    if (lower.contains("alpha") || lower.contains("snapshot") || lower.contains("dev")) {
      maturity = "Alpha";
    } else if (lower.contains("beta")) {
      maturity = "Beta";
    } else if (lower.contains("rc")) {
      maturity = "RC";
    }

    int suffix = version.indexOf('-');
    if (suffix >= 0) version = version.substring(0, suffix);
    int plus = version.indexOf('+');
    if (plus >= 0) version = version.substring(0, plus);
    version = version.trim();
    if (version.isBlank()) version = VERSION;
    return "v" + version + (maturity == null ? "" : " " + maturity);
  }

  /**
   * Returns true if the classes come from a build folder and not from a jar. {@code -Djvn.runningFromSource} overrides
   * this.
   */
  static boolean isRunningFromSource() {
    String override = System.getProperty("jvn.runningFromSource");
    if (override != null && !override.isBlank()) {
      String normalized = override.trim().toLowerCase(Locale.ROOT);
      return normalized.equals("true") || normalized.equals("1") || normalized.equals("yes");
    }
    try {
      CodeSource source = HubVersion.class.getProtectionDomain().getCodeSource();
      if (source == null || source.getLocation() == null) return false;
      Path location = Path.of(source.getLocation().toURI()).toAbsolutePath().normalize();
      if (Files.isDirectory(location)) return true;
      String path = location.toString().replace('\\', '/').toLowerCase(Locale.ROOT);
      return path.contains("/build/classes/") || path.contains("/out/production/");
    } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
      return false;
    }
  }
}
