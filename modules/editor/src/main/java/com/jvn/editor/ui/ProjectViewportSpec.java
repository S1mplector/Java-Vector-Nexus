package com.jvn.editor.ui;

import java.io.File;
import java.io.FileInputStream;
import java.util.Properties;

/** Reads the size of the game's picture from {@code jvn.project}, so that previews in the editor match the game. */
public final class ProjectViewportSpec {
  /** Width in pixels if the project has none. */
  public static final int DEFAULT_WIDTH = 1920;
  /** Height in pixels if the project has none. */
  public static final int DEFAULT_HEIGHT = 1080;

  private ProjectViewportSpec() {
  }

  /**
   * Returns the size of a project's picture. The first valid width and height of the keys for the render size
   * count if both exist. Otherwise {@code width} and {@code height} are used, each with its default.
   *
   * @param projectRoot folder of the project; may be {@code null}
   * @return the size, which is the default one if the file is missing or can't be read
   */
  public static Dimensions resolve(File projectRoot) {
    int width = DEFAULT_WIDTH;
    int height = DEFAULT_HEIGHT;

    if (projectRoot == null || !projectRoot.isDirectory()) {
      return new Dimensions(width, height);
    }

    File manifest = new File(projectRoot, "jvn.project");
    if (!manifest.isFile()) return new Dimensions(width, height);

    try (FileInputStream fis = new FileInputStream(manifest)) {
      Properties p = new Properties();
      p.load(fis);
      Integer renderWidth = firstPositiveIntNullable(
          p.getProperty("renderWidth"),
          p.getProperty("display.renderWidth"),
          p.getProperty("logicalWidth"),
          p.getProperty("display.logicalWidth")
      );
      Integer renderHeight = firstPositiveIntNullable(
          p.getProperty("renderHeight"),
          p.getProperty("display.renderHeight"),
          p.getProperty("logicalHeight"),
          p.getProperty("display.logicalHeight")
      );
      if (renderWidth != null && renderHeight != null) {
        width = renderWidth;
        height = renderHeight;
      } else {
        width = firstPositiveInt(width, p.getProperty("width"));
        height = firstPositiveInt(height, p.getProperty("height"));
      }
    } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
      // Fall back to defaults when project manifest can't be read.
    }

    return new Dimensions(width, height);
  }

  /** Returns the first positive number, or the fallback. */
  private static int firstPositiveInt(int fallback, String... values) {
    Integer parsed = firstPositiveIntNullable(values);
    return parsed != null ? parsed : fallback;
  }

  /** Returns the first positive number, or {@code null}. Blank and invalid values are skipped. */
  private static Integer firstPositiveIntNullable(String... values) {
    if (values == null) return null;
    for (String raw : values) {
      if (raw == null || raw.isBlank()) continue;
      try {
        int value = Integer.parseInt(raw.trim());
        if (value > 0) return value;
      } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
        // Keep scanning remaining candidates.
      }
    }
    return null;
  }

  /** Size of the picture in pixels. */
  public static record Dimensions(int width, int height) {
    /** Returns the width divided by the height, or that of the default size if the height isn't positive. */
    public double aspect() {
      if (height <= 0) return DEFAULT_WIDTH / (double) DEFAULT_HEIGHT;
      return width / (double) height;
    }
  }
}
