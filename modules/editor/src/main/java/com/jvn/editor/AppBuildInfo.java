package com.jvn.editor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.Locale;
import java.util.logging.Logger;

/**
 * Finds the version of the running editor and whether it runs from source. The version comes from the
 * {@code jvn.version} system property, the jar's manifest or the bundled version, in that order. Nothing is
 * cached; each call looks again.
 */
public final class AppBuildInfo {
  private static final Logger log = Logger.getLogger(AppBuildInfo.class.getName());
  /** Returns the version that is bundled with the license texts, or {@code dev} if it can't be read. */
  private static String bundledVersion() {
    try {
      return com.jvn.licensing.LicenseTerms.applicationVersion();
    } catch (java.io.IOException missingMetadata) {
      return "dev";
    }
  }

  private AppBuildInfo() {
  }

  /**
   * Returns the build that a class was loaded from.
   *
   * @param anchor a class of the application, used to find its jar or build folder
   */
  public static BuildInfo resolve(Class<?> anchor) {
    return new BuildInfo(displayVersionLabel(resolveRawVersion(anchor)), isRunningFromSource(anchor));
  }

  /**
   * Turns a raw version such as {@code 1.2.0-beta.3} into a label such as {@code v1.2.0 Beta}. Everything after
   * the first {@code -} or {@code +} is dropped, except for the stage of development, which is recognized by
   * words such as {@code snapshot}, {@code beta} and {@code rc}.
   *
   * @param rawVersion version with or without a leading {@code v}. {@code null}, a blank text or {@code dev}
   *     gives the bundled version.
   */
  static String displayVersionLabel(String rawVersion) {
    String raw = rawVersion == null ? "" : rawVersion.trim();
    if (raw.isBlank() || raw.equalsIgnoreCase("dev") || raw.equalsIgnoreCase("vdev")) {
      return "v" + bundledVersion();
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
    if (version.isBlank()) version = bundledVersion();

    return "v" + version + (maturity == null ? "" : " " + maturity);
  }

  /** Returns the version as set by the starting script or the build, or {@code dev} if neither has set one. */
  private static String resolveRawVersion(Class<?> anchor) {
    String version = System.getProperty("jvn.version");
    if (version != null && !version.isBlank()) return version.trim();
    Package pkg = anchor == null ? null : anchor.getPackage();
    if (pkg != null && pkg.getImplementationVersion() != null && !pkg.getImplementationVersion().isBlank()) {
      return pkg.getImplementationVersion().trim();
    }
    return "dev";
  }

  /**
   * Returns whether the class was loaded from compiled classes and not from a package. The system property
   * {@code jvn.runningFromSource} overrides what is found. If the place can't be determined, the answer is
   * {@code false}.
   */
  private static boolean isRunningFromSource(Class<?> anchor) {
    String override = System.getProperty("jvn.runningFromSource");
    if (override != null && !override.isBlank()) {
      String normalized = override.trim().toLowerCase(Locale.ROOT);
      return normalized.equals("true") || normalized.equals("1") || normalized.equals("yes");
    }

    try {
      CodeSource source = anchor == null ? null : anchor.getProtectionDomain().getCodeSource();
      if (source == null || source.getLocation() == null) return false;
      Path location = Path.of(source.getLocation().toURI()).toAbsolutePath().normalize();
      if (Files.isDirectory(location)) return true;
      String path = location.toString().replace('\\', '/').toLowerCase(Locale.ROOT);
      return path.contains("/build/classes/") || path.contains("/out/production/");
    } catch (Exception e) {
      log.warning("Failed to determine if running from source: " + e.getMessage());
      return false;
    }
  }

  /**
   * A build of the editor.
   *
   * @param versionLabel version as shown to the user, such as {@code v1.2.0 Beta}
   * @param runningFromSource whether it runs from compiled classes instead of a package
   */
  public record BuildInfo(String versionLabel, boolean runningFromSource) {
    /** Returns a note that the editor runs from source, or an empty string. */
    public String sourceLabel() {
      return runningFromSource ? "Running from source" : "";
    }

    /** Returns the version label, followed by a note if the editor runs from source. */
    public String fullLabel() {
      return runningFromSource ? versionLabel + " | Running from source" : versionLabel;
    }
  }
}
