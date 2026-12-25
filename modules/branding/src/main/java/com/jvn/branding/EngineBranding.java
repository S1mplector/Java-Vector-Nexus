package com.jvn.branding;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Engine identity, bundled fallback artwork, and the project Settings wordmark. */
public final class EngineBranding {
  public static final String POLICY = "jvn-settings-credit-v1";
  private static final String SETTINGS_MARK = "assets/branding/jvn.svg";
  private static final String VERSION = loadVersion();
  private EngineBranding() {}

  public static String version() { return VERSION; }
  public static String accessibleCredit() { return "Made with JVN (" + VERSION + ")"; }
  /** Drawing the logo takes about half a second the first time, so avoid that on the user interface thread. */
  public static BufferedImage logo() { return Logo.IMAGE; }
  public static BufferedImage settingsLogo() {
    String root = System.getProperty("jvn.assets.root", "");
    Path file = root.isBlank() ? null : Path.of(root).resolve(SETTINGS_MARK);
    if (file != null && !Files.isRegularFile(file)) return logo();
    try (InputStream in = file == null
        ? EngineBranding.class.getResourceAsStream("/game/" + SETTINGS_MARK)
        : Files.newInputStream(file)) {
      if (in == null) return logo();
      BufferedImage mark = SvgRasterizer.render(in, 760);
      // A transparent or uniformly faint image cannot supply the required lettering.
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
      if (version.isBlank() || !"required".equals(p.getProperty("settings.attribution")))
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
