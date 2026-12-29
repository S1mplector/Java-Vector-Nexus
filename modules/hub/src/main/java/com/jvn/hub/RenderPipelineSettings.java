package com.jvn.hub;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * Settings for how JavaFX draws the editor and games, and the rules for passing them to a program that the Hub
 * starts.
 *
 * <p>The renderer is stored with the editor's preferences, because the editor can change it too. Everything
 * else is in {@code ~/.jvn-editor/render-pipeline.properties}, which the started program reads itself. Only the
 * renderer and the setting for GLX are also passed on in the environment, by {@link #applyLaunchEnvironment}.
 */
final class RenderPipelineSettings {
  /** Key of the renderer in the editor's preferences. */
  static final String GRAPHICS_MODE_KEY = "graphics.mode";
  /** System property that sets the renderer of a program. */
  static final String GRAPHICS_MODE_PROPERTY = "jvn.graphics.mode";
  /** Environment variable that sets the renderer of a program. */
  static final String GRAPHICS_MODE_ENVIRONMENT = "JVN_GRAPHICS_MODE";
  /** Environment variable that switches off the repair of GLX problems in the launch script. */
  static final String DISABLE_GLX_RECOVERY_ENVIRONMENT = "JVN_DISABLE_GLX_FALLBACK";

  private static final String VSYNC_KEY = "render.vsync";
  private static final String DIRTY_REGIONS_KEY = "render.dirtyRegions";
  private static final String OCCLUSION_CULLING_KEY = "render.occlusionCulling";
  private static final String SHAPE_CACHE_KEY = "render.shapeCache";
  private static final String VERBOSE_KEY = "diagnostics.verbose";
  private static final String SHOW_DIRTY_REGIONS_KEY = "diagnostics.showDirtyRegions";
  private static final String SHOW_OVERDRAW_KEY = "diagnostics.showOverdraw";
  private static final String PRINT_RENDER_GRAPH_KEY = "diagnostics.printRenderGraph";
  private static final String LINUX_GLX_RECOVERY_KEY = "linux.glxRecovery";

  /**
   * Which renderer JavaFX should use. This is a wish: without a working graphics driver, JavaFX uses software
   * in every case.
   */
  enum Mode {
    AUTO(
        "auto",
        "Adaptive Selection",
        "JavaFX selects the best available renderer for the machine."),
    HARDWARE(
        "hardware",
        "GPU Preferred",
        "Prefer the native GPU pipeline while retaining a software fallback."),
    SOFTWARE(
        "software",
        "Software Compatibility",
        "Use the CPU renderer for driver troubleshooting and maximum compatibility.");

    private final String id;
    private final String displayName;
    private final String description;

    /**
     * Creates a choice.
     *
     * @param id value for files and the environment
     * @param displayName name in the interface
     * @param description explanation in the interface
     */
    Mode(String id, String displayName, String description) {
      this.id = id;
      this.displayName = displayName;
      this.description = description;
    }

    /** Returns the value for files and the environment. */
    String id() {
      return id;
    }

    /** Returns the name for the interface. */
    String displayName() {
      return displayName;
    }

    /** Returns the explanation for the interface. */
    String description() {
      return description;
    }

    /**
     * Returns a text for the user about which renderers JavaFX tries, in this order.
     *
     * @param operatingSystem name of the system as in {@code os.name}; {@code null} counts as unknown
     */
    String backendOrder(String operatingSystem) {
      String os = operatingSystem == null ? "" : operatingSystem.toLowerCase(Locale.ROOT);
      return switch (this) {
        case AUTO -> "JavaFX platform default";
        case HARDWARE -> {
          if (os.contains("win")) yield "Direct3D → software";
          if (os.contains("mac")) yield "OpenGL ES2 → software";
          yield "OpenGL ES2 → software";
        }
        case SOFTWARE -> "Software renderer only";
      };
    }

    /**
     * Returns the renderer for a stored value, in any case. Several other names are understood too. A blank or
     * unknown one gives {@link #AUTO}.
     */
    static Mode parse(String value) {
      if (value == null || value.isBlank()) return AUTO;
      return switch (value.trim().toLowerCase(Locale.ROOT)) {
        case "gpu", "hardware", "accelerated", "prefer-gpu" -> HARDWARE;
        case "sw", "software", "compatibility" -> SOFTWARE;
        default -> AUTO;
      };
    }
  }

  /**
   * Which shapes JavaFX keeps as finished pictures instead of calculating them again in each frame. This takes
   * graphics memory.
   */
  enum ShapeCache {
    COMPLEX("complex", "Complex Shapes (Recommended)"),
    ALL("all", "All Shapes"),
    OFF("false", "Disabled");

    private final String id;
    private final String displayName;

    /**
     * Creates a choice.
     *
     * @param id value for the settings file
     * @param displayName name in the interface
     */
    ShapeCache(String id, String displayName) {
      this.id = id;
      this.displayName = displayName;
    }

    /** Returns the value for the settings file. */
    String id() {
      return id;
    }

    /** Returns the name for the interface. */
    String displayName() {
      return displayName;
    }

    /** Returns the choice for a stored value, in any case. A blank or unknown one gives {@link #COMPLEX}. */
    static ShapeCache parse(String value) {
      if (value == null || value.isBlank()) return COMPLEX;
      return switch (value.trim().toLowerCase(Locale.ROOT)) {
        case "all", "true" -> ALL;
        case "off", "false", "none", "disabled" -> OFF;
        default -> COMPLEX;
      };
    }
  }

  /**
   * The settings besides the renderer. The methods starting with {@code with} return a copy in which one value
   * differs.
   *
   * @param vsync whether drawing waits for the display, which prevents torn pictures
   * @param dirtyRegions whether only the changed parts of a window are drawn again; always true if
   *     {@code printRenderGraph} is, because JavaFX needs it for that
   * @param occlusionCulling whether covered parts are left out
   * @param shapeCache which shapes are kept as pictures; {@code null} becomes {@link ShapeCache#COMPLEX}
   * @param verbose whether JavaFX prints details about its renderer
   * @param showDirtyRegions whether the parts that are drawn again are marked in the window
   * @param showOverdraw whether pixels that are drawn several times are marked in the window
   * @param printRenderGraph whether JavaFX prints its render graph, see {@link RenderGraphCapture}
   * @param linuxGlxRecovery whether the launch script may repair GLX problems on Linux
   * @param previewMaxFps frame rate limit of previews, from 15 to 240, or 0 to choose it automatically; other
   *     values are moved into that range
   */
  record Options(
      boolean vsync,
      boolean dirtyRegions,
      boolean occlusionCulling,
      ShapeCache shapeCache,
      boolean verbose,
      boolean showDirtyRegions,
      boolean showOverdraw,
      boolean printRenderGraph,
      boolean linuxGlxRecovery,
      int previewMaxFps) {

    Options {
      shapeCache = shapeCache == null ? ShapeCache.COMPLEX : shapeCache;
      if (previewMaxFps != 0) previewMaxFps = Math.max(15, Math.min(240, previewMaxFps));
      // Prism builds its printable render tree from dirty-region roots.
      if (printRenderGraph) dirtyRegions = true;
    }

    /** Returns the settings that apply until the user changes something. All diagnostic output is off. */
    static Options defaults() {
      return new Options(true, true, true, ShapeCache.COMPLEX, false, false, false, false, true, 0);
    }

    /** Returns these settings with or without waiting for the display. */
    Options withVsync(boolean value) {
      return new Options(value, dirtyRegions, occlusionCulling, shapeCache,
          verbose, showDirtyRegions, showOverdraw, printRenderGraph, linuxGlxRecovery, previewMaxFps);
    }

    /**
     * Returns these settings with drawing of only the changed parts switched on or off. It stays on while the
     * render graph is printed.
     */
    Options withDirtyRegions(boolean value) {
      return new Options(vsync, value, occlusionCulling, shapeCache,
          verbose, showDirtyRegions, showOverdraw, printRenderGraph, linuxGlxRecovery, previewMaxFps);
    }

    /** Returns these settings with leaving out covered parts switched on or off. */
    Options withOcclusionCulling(boolean value) {
      return new Options(vsync, dirtyRegions, value, shapeCache,
          verbose, showDirtyRegions, showOverdraw, printRenderGraph, linuxGlxRecovery, previewMaxFps);
    }

    /** Returns these settings with another choice of cached shapes. */
    Options withShapeCache(ShapeCache value) {
      return new Options(vsync, dirtyRegions, occlusionCulling, value,
          verbose, showDirtyRegions, showOverdraw, printRenderGraph, linuxGlxRecovery, previewMaxFps);
    }

    /** Returns these settings with details about the renderer switched on or off. */
    Options withVerbose(boolean value) {
      return new Options(vsync, dirtyRegions, occlusionCulling, shapeCache,
          value, showDirtyRegions, showOverdraw, printRenderGraph, linuxGlxRecovery, previewMaxFps);
    }

    /** Returns these settings with marks for redrawn parts switched on or off. */
    Options withShowDirtyRegions(boolean value) {
      return new Options(vsync, dirtyRegions, occlusionCulling, shapeCache,
          verbose, value, showOverdraw, printRenderGraph, linuxGlxRecovery, previewMaxFps);
    }

    /** Returns these settings with marks for pixels drawn several times switched on or off. */
    Options withShowOverdraw(boolean value) {
      return new Options(vsync, dirtyRegions, occlusionCulling, shapeCache,
          verbose, showDirtyRegions, value, printRenderGraph, linuxGlxRecovery, previewMaxFps);
    }

    /**
     * Returns these settings with printing of the render graph switched on or off. Switching it on also makes
     * JavaFX draw only the changed parts, and switching it off again doesn't undo that.
     */
    Options withPrintRenderGraph(boolean value) {
      return new Options(vsync, dirtyRegions, occlusionCulling, shapeCache,
          verbose, showDirtyRegions, showOverdraw, value, linuxGlxRecovery, previewMaxFps);
    }

    /** Returns these settings with the repair of GLX problems switched on or off. */
    Options withLinuxGlxRecovery(boolean value) {
      return new Options(vsync, dirtyRegions, occlusionCulling, shapeCache,
          verbose, showDirtyRegions, showOverdraw, printRenderGraph, value, previewMaxFps);
    }

    /** Returns these settings with another frame rate limit for previews, or 0 to choose it automatically. */
    Options withPreviewMaxFps(int value) {
      return new Options(vsync, dirtyRegions, occlusionCulling, shapeCache,
          verbose, showDirtyRegions, showOverdraw, printRenderGraph, linuxGlxRecovery, value);
    }

    /** Returns whether any diagnostic output is on. It slows the program down. */
    boolean diagnosticsEnabled() {
      return verbose || showDirtyRegions || showOverdraw || printRenderGraph;
    }
  }

  private RenderPipelineSettings() {}

  /** Returns the editor's preferences file in the user's home folder. */
  static Path defaultPreferencesFile() {
    return Path.of(
        System.getProperty("user.home", "."),
        ".jvn-editor",
        "editor-preferences.properties");
  }

  /** Returns the file for all settings but the renderer, in the user's home folder. */
  static Path defaultTuningFile() {
    return Path.of(
        System.getProperty("user.home", "."),
        ".jvn-editor",
        "render-pipeline.properties");
  }

  /** Reads the renderer from the editor's preferences. A missing or unreadable file gives {@link Mode#AUTO}. */
  static Mode load(Path preferencesFile) {
    if (preferencesFile == null || !Files.isRegularFile(preferencesFile)) return Mode.AUTO;
    Properties properties = new Properties();
    try (InputStream input = Files.newInputStream(preferencesFile)) {
      properties.load(input);
      return Mode.parse(properties.getProperty(GRAPHICS_MODE_KEY));
    } catch (IOException | IllegalArgumentException ignored) {
      return Mode.AUTO;
    }
  }

  /**
   * Writes the renderer to the editor's preferences and keeps the other values in that file. If the file has an
   * invalid escape, the values after it are lost.
   *
   * @param requestedMode the renderer; {@code null} counts as {@link Mode#AUTO}
   * @throws IOException if there is no path or the file can't be read or written; the old file then stays as it
   *     was
   */
  static void save(Path preferencesFile, Mode requestedMode) throws IOException {
    if (preferencesFile == null) throw new IOException("Graphics preferences path is unavailable.");
    Mode mode = requestedMode == null ? Mode.AUTO : requestedMode;
    Properties properties = new Properties();
    if (Files.isRegularFile(preferencesFile)) {
      try (InputStream input = Files.newInputStream(preferencesFile)) {
        properties.load(input);
      } catch (IllegalArgumentException ignored) {
        // Preserve forward progress if a hand-edited preferences file contains malformed escapes.
      }
    }
    properties.setProperty(GRAPHICS_MODE_KEY, mode.id());

    writeProperties(preferencesFile, properties, "JVN Editor Preferences");
  }

  /**
   * Reads all settings but the renderer. A missing or unreadable file gives the defaults, and so does each
   * single value that is missing or can't be read.
   */
  static Options loadOptions(Path tuningFile) {
    Options defaults = Options.defaults();
    if (tuningFile == null || !Files.isRegularFile(tuningFile)) return defaults;
    Properties properties = new Properties();
    try (InputStream input = Files.newInputStream(tuningFile)) {
      properties.load(input);
      return new Options(
          ProjectIconThemeSettings.readBoolean(properties, VSYNC_KEY, defaults.vsync()),
          ProjectIconThemeSettings.readBoolean(properties, DIRTY_REGIONS_KEY, defaults.dirtyRegions()),
          ProjectIconThemeSettings.readBoolean(properties, OCCLUSION_CULLING_KEY, defaults.occlusionCulling()),
          ShapeCache.parse(properties.getProperty(SHAPE_CACHE_KEY)),
          ProjectIconThemeSettings.readBoolean(properties, VERBOSE_KEY, defaults.verbose()),
          ProjectIconThemeSettings.readBoolean(properties, SHOW_DIRTY_REGIONS_KEY, defaults.showDirtyRegions()),
          ProjectIconThemeSettings.readBoolean(properties, SHOW_OVERDRAW_KEY, defaults.showOverdraw()),
          ProjectIconThemeSettings.readBoolean(properties, PRINT_RENDER_GRAPH_KEY, defaults.printRenderGraph()),
          ProjectIconThemeSettings.readBoolean(properties, LINUX_GLX_RECOVERY_KEY, defaults.linuxGlxRecovery()),
          readPreviewMaxFps(properties));
    } catch (IOException | IllegalArgumentException ignored) {
      return defaults;
    }
  }

  /**
   * Writes all settings but the renderer.
   *
   * @param requestedOptions the settings; {@code null} writes the defaults
   * @throws IOException if there is no path or the file can't be written; the old file then stays as it was
   */
  static void saveOptions(Path tuningFile, Options requestedOptions) throws IOException {
    if (tuningFile == null) throw new IOException("Render Pipeline settings path is unavailable.");
    Options options = requestedOptions == null ? Options.defaults() : requestedOptions;
    Properties properties = new Properties();
    properties.setProperty("render.previewMaxFps", Integer.toString(options.previewMaxFps()));
    properties.setProperty(VSYNC_KEY, Boolean.toString(options.vsync()));
    properties.setProperty(DIRTY_REGIONS_KEY, Boolean.toString(options.dirtyRegions()));
    properties.setProperty(OCCLUSION_CULLING_KEY, Boolean.toString(options.occlusionCulling()));
    properties.setProperty(SHAPE_CACHE_KEY, options.shapeCache().id());
    properties.setProperty(VERBOSE_KEY, Boolean.toString(options.verbose()));
    properties.setProperty(SHOW_DIRTY_REGIONS_KEY, Boolean.toString(options.showDirtyRegions()));
    properties.setProperty(SHOW_OVERDRAW_KEY, Boolean.toString(options.showOverdraw()));
    properties.setProperty(PRINT_RENDER_GRAPH_KEY, Boolean.toString(options.printRenderGraph()));
    properties.setProperty(LINUX_GLX_RECOVERY_KEY, Boolean.toString(options.linuxGlxRecovery()));
    writeProperties(tuningFile, properties, "JVN Render Pipeline Settings");
  }

  /**
   * Reads the frame rate limit of previews. A value outside of the allowed range counts as 0, which means
   * automatic.
   */
  private static int readPreviewMaxFps(Properties properties) {
    try {
      int value = Integer.parseInt(properties.getProperty("render.previewMaxFps", "0").trim());
      return value >= 15 && value <= 240 ? value : 0;
    } catch (NumberFormatException ignored) {
      return 0;
    }
  }

  /**
   * Returns the folder for recordings of the profiler: the one in {@code JVN_PROFILE_DIR} or the usual place
   * for such files on the system. It need not exist.
   *
   * @param operatingSystem name of the system as in {@code os.name}
   * @param home the user's home folder
   * @param environment environment variables to use
   */
  static Path profileDirectory(String operatingSystem, Path home, Map<String, String> environment) {
    String explicit = environment.getOrDefault("JVN_PROFILE_DIR", "");
    if (!explicit.isBlank()) return Path.of(explicit).toAbsolutePath().normalize();
    String os = operatingSystem.toLowerCase(Locale.ROOT);
    if (os.contains("mac") || os.contains("darwin")) {
      return home.resolve("Library/Application Support/JVN Engine Hub/profiles");
    }
    if (os.startsWith("windows")) {
      String local = environment.getOrDefault("LOCALAPPDATA", "");
      return (local.isBlank() ? home : Path.of(local)).resolve("JVN Engine Hub/profiles");
    }
    String state = environment.getOrDefault("XDG_STATE_HOME", "");
    return (state.isBlank() ? home.resolve(".local/state") : Path.of(state)).resolve("jvn-engine-hub/profiles");
  }

  /** Returns the frame rate limit of previews as a text for the user. */
  static String previewBudgetSummary(Options options) {
    return options.previewMaxFps() == 0 ? "Automatic (GPU 60 / software 30 FPS)"
        : options.previewMaxFps() + " FPS";
  }

  /**
   * Writes a properties file through a temporary file next to it, so that a crash while writing leaves the old
   * file intact.
   */
  private static void writeProperties(Path target, Properties properties, String comment)
      throws IOException {
    Path parent = target.toAbsolutePath().getParent();
    if (parent == null) throw new IOException("Graphics preferences folder is unavailable.");
    Files.createDirectories(parent);
    Path temporary = Files.createTempFile(parent, "render-preferences-", ".tmp");
    try {
      try (OutputStream output = Files.newOutputStream(temporary)) {
        properties.store(output, comment);
      }
      try {
        Files.move(
            temporary,
            target,
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException ignored) {
        Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
      }
    } finally {
      Files.deleteIfExists(temporary);
    }
  }

  /** Returns whether a Gradle task starts a JavaFX program to which the render settings apply. */
  static boolean isManagedGradleTask(String task) {
    if (task == null) return false;
    return switch (task.trim()) {
      case ":editor:run", ":editor:runLauncher", ":editor:probeGraphics", ":editor:benchmarkGraphics", ":runtime:run" -> true;
      default -> false;
    };
  }

  /**
   * Returns whether a command starts such a program, either with the launch script, with the prepared files of
   * a packaged Hub or with one of the tasks from {@link #isManagedGradleTask}.
   */
  static boolean isManagedLaunchCommand(List<String> command) {
    if (command == null) return false;
    for (String token : command) {
      if (token == null) continue;
      String normalized = token.replace('\\', '/').toLowerCase(Locale.ROOT);
      if (normalized.endsWith("/scripts/launch-app.sh")
          || normalized.startsWith("@.jvn-desktop/")
          || isManagedGradleTask(token)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Adds the variables to the environment of a program that is about to start. They set the renderer, control
   * the repair of GLX problems and ask the program to report frame rates, which {@link RenderSession} reads.
   *
   * @param environment variables of the new process, which are changed
   * @param command command that will be run
   * @param requestedMode the renderer; {@code null} counts as {@link Mode#AUTO}
   * @param requestedOptions the settings; {@code null} counts as the defaults
   * @return whether anything was changed; false if the command starts another kind of program
   */
  static boolean applyLaunchEnvironment(
      Map<String, String> environment,
      List<String> command,
      Mode requestedMode,
      Options requestedOptions) {
    if (environment == null || !isManagedLaunchCommand(command)) return false;
    Mode mode = requestedMode == null ? Mode.AUTO : requestedMode;
    Options options = requestedOptions == null ? Options.defaults() : requestedOptions;
    environment.put(GRAPHICS_MODE_ENVIRONMENT, mode.id());
    environment.put("JVN_HUB_RENDER_STATS", "1");
    if (options.linuxGlxRecovery()) {
      environment.remove(DISABLE_GLX_RECOVERY_ENVIRONMENT);
    } else {
      environment.put(DISABLE_GLX_RECOVERY_ENVIRONMENT, "1");
    }
    return true;
  }
}
