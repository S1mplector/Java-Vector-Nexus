package com.jvn.branding;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Engine identity, bundled fallback artwork, and the project Settings wordmark. */
public final class EngineBranding {
  public static final String POLICY = "jvn-package-v2";
  private static final String SETTINGS_MARK = "assets/branding/jvn.svg";
  private static final String VERSION = loadVersion();
  private EngineBranding() {}

  /** Returns the version of the engine. */
  public static String version() { return VERSION; }
  /** Returns the engine credit as text, for screen readers. */
  public static String accessibleCredit() { return "Made with JVN (" + VERSION + ")"; }
  /** Drawing the logo takes about half a second the first time, so avoid that on the user interface thread. */
  public static BufferedImage logo() { return Logo.IMAGE; }
  /**
   * Draws the logo for the settings: the project's own {@code assets/branding/jvn.svg} or, if that is missing,
   * unreadable or too faint, the engine's logo.
   */
  public static BufferedImage settingsLogo() {
    String root = System.getProperty("jvn.assets.root", "");
    Path file = root.isBlank() ? null : Path.of(root).resolve(SETTINGS_MARK);
    if (file != null && !Files.isRegularFile(file)) return logo();
    try (InputStream in = file == null
        ? EngineBranding.class.getResourceAsStream("/game/" + SETTINGS_MARK)
        : Files.newInputStream(file)) {
      if (in == null) return logo();
      BufferedImage mark = SvgRasterizer.render(in, 760);
      // Fall back to the bundled artwork for transparent or uniformly faint marks.
      // Reading the actual letters and judging their contrast requires visual review.
      for (int y = 0; y < mark.getHeight(); y++) {
        for (int x = 0; x < mark.getWidth(); x++) {
          if ((mark.getRGB(x, y) >>> 24) >= 191) return mark;
        }
      }
    } catch (IOException | RuntimeException ex) {
      System.err.println("Could not render " + SETTINGS_MARK + ": " + ex.getMessage());
    }
    return logo();
  }

  /** Returns the contents of the engine's logo as an SVG file. */
  public static byte[] svg() {
    try (var input = EngineBranding.class.getResourceAsStream("jvn_logo.svg")) {
      if (input == null) throw new IllegalStateException("Official JVN SVG is missing");
      return input.readAllBytes();
    } catch (IOException e) { throw new IllegalStateException("Cannot read official JVN SVG", e); }
  }
  private static String loadVersion() {
    try (var input = EngineBranding.class.getResourceAsStream("engine.properties")) {
      if (input == null) throw new IllegalStateException("Engine branding metadata is missing");
      var p = new Properties(); p.load(input);
      String version = p.getProperty("version", "");
      if (version.isBlank() || !POLICY.equals(p.getProperty("policy")))
        throw new IllegalStateException("Invalid engine branding metadata");
      return version;
    } catch (IOException e) { throw new IllegalStateException(e); }
  }
  /** Draws the logo on first use, so that reading the version doesn't. */
  private static final class Logo {
    private static final BufferedImage IMAGE = renderLogo();
  }

  private static BufferedImage renderLogo() {
    try {
      return SvgRasterizer.render(new ByteArrayInputStream(svg()), 760);
    } catch (IOException e) { throw new IllegalStateException("Cannot render official JVN SVG", e); }
  }
}
