package com.jvn.core.diagnostics;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/**
 * Chooses how JavaFX renders, by setting the system properties of Prism, its rendering engine. These are read
 * when the JavaFX toolkit starts, so {@link #configure()} must run before that.
 *
 * <p>The mode is {@code auto}, {@code hardware} or {@code software}. It comes from the system property
 * {@value #MODE_PROPERTY}, the environment variable {@value #MODE_ENVIRONMENT} or the editor's preferences, in
 * this order. Hardware mode keeps the software renderer as the last choice, so that a problem with the graphics
 * driver can't make JVN unusable.
 *
 * <p>Finer settings come from {@code ~/.jvn-editor/render-pipeline.properties}. A Prism property that was
 * already set, for example on the command line, always wins over that file.
 */
public final class GraphicsPipeline {
  /**
   * System property with the wanted {@link Mode}. {@link #configure()} replaces it with the mode that was
   * chosen.
   */
  public static final String MODE_PROPERTY = "jvn.graphics.mode";
  /** Environment variable with the wanted {@link Mode}, used if the system property isn't set. */
  public static final String MODE_ENVIRONMENT = "JVN_GRAPHICS_MODE";
  /** System property with another path for the file of finer settings. */
  static final String SETTINGS_FILE_PROPERTY = "jvn.graphics.settingsFile";
  /** The renderers that Prism tries, in order, separated by commas. */
  static final String PRISM_ORDER_PROPERTY = "prism.order";
  /** Makes Prism use the graphics card even if it isn't on its list of supported ones. */
  static final String PRISM_FORCE_GPU_PROPERTY = "prism.forceGPU";
  /** Whether drawing waits for the screen's refresh. */
  static final String PRISM_VSYNC_PROPERTY = "prism.vsync";
  /** Whether only the parts of a window that changed are drawn again. */
  static final String PRISM_DIRTY_REGIONS_PROPERTY = "prism.dirtyopts";
  /** Whether objects that are hidden behind others are skipped. */
  static final String PRISM_OCCLUSION_CULLING_PROPERTY = "prism.occlusion.culling";
  /** Which shapes are kept as finished pictures: {@code all}, {@code complex} or {@code false}. */
  static final String PRISM_SHAPE_CACHE_PROPERTY = "prism.cacheshapes";
  /** Whether Prism prints which renderer it uses. */
  static final String PRISM_VERBOSE_PROPERTY = "prism.verbose";
  /** Whether the parts that are drawn again are marked, to find unneeded drawing. */
  static final String PRISM_SHOW_DIRTY_PROPERTY = "prism.showdirty";
  /** Whether places that are drawn several times in a frame are marked. */
  static final String PRISM_SHOW_OVERDRAW_PROPERTY = "prism.showoverdraw";
  /** Whether Prism prints the tree of what it draws. See {@link #configureRenderGraphRoots}. */
  static final String PRISM_PRINT_RENDER_GRAPH_PROPERTY = "prism.printrendergraph";
  /** Whether JavaFX prints how long the steps of each frame take. */
  static final String JAVAFX_PULSE_LOGGER_PROPERTY = "javafx.pulseLogger";

  /** The kind of rendering that was asked for. {@code AUTO} leaves the choice to JavaFX. */
  public enum Mode {
    AUTO,
    HARDWARE,
    SOFTWARE;

    /**
     * Reads a mode, accepting aliases such as {@code gpu} and {@code sw}. Blank and unknown values mean
     * {@link #AUTO}.
     */
    public static Mode parse(String value) {
      if (value == null || value.isBlank()) return AUTO;
      return switch (value.trim().toLowerCase(Locale.ROOT)) {
        case "gpu", "hardware", "accelerated", "prefer-gpu" -> HARDWARE;
        case "sw", "software", "compatibility" -> SOFTWARE;
        default -> AUTO;
      };
    }
  }

  private GraphicsPipeline() {
  }

  /**
   * Apply the requested pipeline preference. Call this before {@code Application.launch()}.
   *
   * @return the normalized requested mode
   */
  public static Mode configure() {
    applyUserTuning();
    if ("1".equals(System.getenv("JVN_HUB_RENDER_STATS"))) System.setProperty(PRISM_VERBOSE_PROPERTY, "true");
    configureRenderGraphRoots();
    Mode mode = requestedMode();
    // Launch settings are immutable for this process; the HUD must not reread disk every frame.
    System.setProperty(MODE_PROPERTY, mode.name().toLowerCase(Locale.ROOT));
    if (System.getProperty(PRISM_ORDER_PROPERTY) == null) {
      switch (mode) {
        case HARDWARE -> System.setProperty(PRISM_ORDER_PROPERTY, preferredHardwareOrder());
        case SOFTWARE -> System.setProperty(PRISM_ORDER_PROPERTY, "sw");
        case AUTO -> {
          // Leave Prism untouched so JavaFX can select its platform default.
        }
      }
    }
    return mode;
  }

  /**
   * Returns the mode asked for by the system property, else by the environment variable, else by the user's
   * saved preference.
   */
  public static Mode requestedMode() {
    String property = System.getProperty(MODE_PROPERTY);
    if (property != null && !property.isBlank()) return Mode.parse(property);
    String environment = System.getenv(MODE_ENVIRONMENT);
    if (environment != null && !environment.isBlank()) return Mode.parse(environment);
    return Mode.parse(readUserPreference());
  }

  /** A compact description suitable for logs and the runtime performance HUD. */
  public static String statusText() {
    Mode mode = requestedMode();
    String order = System.getProperty(PRISM_ORDER_PROPERTY);
    return switch (mode) {
      case HARDWARE -> "GPU preferred (" + cleanOrder(order, preferredHardwareOrder()) + ")";
      case SOFTWARE -> "Software (" + cleanOrder(order, "sw") + ")";
      case AUTO -> order == null || order.isBlank()
          ? "Auto (JavaFX)"
          : "Auto (" + order.trim() + ")";
    };
  }

  /** Returns the renderers to try in hardware mode: Direct3D on Windows and OpenGL elsewhere, then software. */
  static String preferredHardwareOrder() {
    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    if (os.contains("win")) return "d3d,sw";
    if (os.contains("mac")) return "es2,sw";
    return "es2,sw";
  }

  /** Returns the order without surrounding spaces, or the fallback if it is blank. */
  private static String cleanOrder(String order, String fallback) {
    return order == null || order.isBlank() ? fallback : order.trim();
  }

  /**
   * Applies the user's file of finer settings. Properties that are already set are kept, unknown and malformed
   * values are ignored, and so is a file that can't be read. A limit for the editor's preview is used only from
   * 15 through 240 frames per second.
   */
  private static void applyUserTuning() {
    Path file = renderSettingsFile();
    if (!Files.isRegularFile(file)) return;
    Properties properties = new Properties();
    try (InputStream input = Files.newInputStream(file)) {
      properties.load(input);
    } catch (Exception ignored) {
      return;
    }
    applyBooleanSetting(properties, "render.vsync", PRISM_VSYNC_PROPERTY);
    applyBooleanSetting(properties, "render.dirtyRegions", PRISM_DIRTY_REGIONS_PROPERTY);
    applyBooleanSetting(properties, "render.occlusionCulling", PRISM_OCCLUSION_CULLING_PROPERTY);
    applyStringSetting(properties, "render.shapeCache", PRISM_SHAPE_CACHE_PROPERTY);
    if (System.getProperty("jvn.editor.previewMaxFps") == null) {
      try {
        int fps = Integer.parseInt(properties.getProperty("render.previewMaxFps", "0").trim());
        if (fps >= 15 && fps <= 240) System.setProperty("jvn.editor.previewMaxFps", Integer.toString(fps));
      } catch (NumberFormatException ignored) {
        // Malformed settings retain automatic frame pacing.
      }
    }
    applyBooleanSetting(properties, "diagnostics.verbose", PRISM_VERBOSE_PROPERTY);
    applyBooleanSetting(properties, "diagnostics.showDirtyRegions", PRISM_SHOW_DIRTY_PROPERTY);
    applyBooleanSetting(properties, "diagnostics.showOverdraw", PRISM_SHOW_OVERDRAW_PROPERTY);
    applyBooleanSetting(properties, "diagnostics.printRenderGraph", PRISM_PRINT_RENDER_GRAPH_PROPERTY);
  }

  /**
   * Turns on partial redrawing if the tree of what is drawn should be printed, because JavaFX makes that tree
   * from the parts it redraws. This overrides the user's choice.
   */
  private static void configureRenderGraphRoots() {
    if (Boolean.parseBoolean(System.getProperty(PRISM_PRINT_RENDER_GRAPH_PROPERTY, "false"))) {
      // ViewPainter derives the printable tree from dirty-region render roots.
      System.setProperty(PRISM_DIRTY_REGIONS_PROPERTY, "true");
    }
  }

  /**
   * Returns the file of finer settings, {@code ~/.jvn-editor/render-pipeline.properties} unless
   * {@link #SETTINGS_FILE_PROPERTY} names another one. It may not exist.
   */
  private static Path renderSettingsFile() {
    String override = System.getProperty(SETTINGS_FILE_PROPERTY);
    if (override != null && !override.isBlank()) return Path.of(override.trim());
    return Path.of(
        System.getProperty("user.home", "."),
        ".jvn-editor",
        "render-pipeline.properties");
  }

  /**
   * Copies an on/off setting to a system property, unless that is already set. Accepts true/false, 1/0, yes/no,
   * on/off and enabled/disabled, and ignores everything else.
   */
  private static void applyBooleanSetting(
      Properties properties,
      String preferenceKey,
      String systemProperty) {
    if (System.getProperty(systemProperty) != null) return;
    String value = properties.getProperty(preferenceKey);
    if (value == null || value.isBlank()) return;
    switch (value.trim().toLowerCase(Locale.ROOT)) {
      case "true", "1", "yes", "on", "enabled" -> System.setProperty(systemProperty, "true");
      case "false", "0", "no", "off", "disabled" -> System.setProperty(systemProperty, "false");
      default -> {
        // Ignore malformed user settings and preserve JavaFX defaults.
      }
    }
  }

  /**
   * Copies the setting for the shape cache to a system property, unless that is already set. Accepts
   * {@code all}, {@code true}, {@code complex} and {@code false}, and ignores everything else.
   */
  private static void applyStringSetting(
      Properties properties,
      String preferenceKey,
      String systemProperty) {
    if (System.getProperty(systemProperty) != null) return;
    String value = properties.getProperty(preferenceKey);
    if (value == null || value.isBlank()) return;
    String normalized = value.trim().toLowerCase(Locale.ROOT);
    if (normalized.equals("all")
        || normalized.equals("true")
        || normalized.equals("complex")
        || normalized.equals("false")) {
      System.setProperty(systemProperty, normalized);
    }
  }

  /**
   * Returns the mode chosen in the editor's preferences, {@code graphics.mode} in
   * {@code ~/.jvn-editor/editor-preferences.properties}. Returns an empty text if there is none or the file
   * can't be read.
   */
  private static String readUserPreference() {
    Path file = Path.of(
        System.getProperty("user.home", "."),
        ".jvn-editor",
        "editor-preferences.properties");
    if (!Files.isRegularFile(file)) return "";
    Properties properties = new Properties();
    try (InputStream input = Files.newInputStream(file)) {
      properties.load(input);
      return properties.getProperty("graphics.mode", "");
    } catch (Exception ignored) {
      return "";
    }
  }
}
