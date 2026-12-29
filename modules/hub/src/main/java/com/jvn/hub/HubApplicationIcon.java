package com.jvn.hub;

import java.awt.Image;
import java.awt.Taskbar;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;

/**
 * Gives the Hub its name and icon on the desktop: in the title bars, the taskbar or Dock and, on macOS, the
 * application menu. It also covers windows that are shown before the main one. A missing or damaged icon file
 * is not an error; the desktop then shows its default icon.
 */
final class HubApplicationIcon {
  /** Name of the application as the desktop shows it. */
  static final String NAME = "JVN Engine Hub";
  private static final String ICON_RESOURCE = "images/jvn_hub_icon.png";

  private HubApplicationIcon() {}

  /**
   * Sets the application's name and Dock icon on macOS and does nothing elsewhere. macOS reads them only when
   * AWT starts, so call it before any window or other AWT class is used.
   *
   * <p>An icon inside a jar is copied to a temporary file first, which is deleted when the Hub exits.
   */
  static void configureMacApplication() {
    if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("mac")) return;
    System.setProperty("apple.awt.application.name", NAME);
    URL icon = HubApplicationIcon.class.getResource(ICON_RESOURCE);
    if (icon == null) return;
    try {
      Path iconPath;
      if ("file".equals(icon.getProtocol())) {
        iconPath = Path.of(icon.toURI());
      } else {
        // AWT's native bootstrap needs a file even when the icon is bundled in a jar.
        iconPath = Files.createTempFile("jvn-engine-hub-", ".png");
        iconPath.toFile().deleteOnExit();
        try (InputStream input = icon.openStream()) {
          Files.copy(input, iconPath, StandardCopyOption.REPLACE_EXISTING);
        }
      }
      System.setProperty("apple.awt.application.icon", iconPath.toString());
    } catch (IOException | java.net.URISyntaxException ignored) {
      // The taskbar can still use the bundled image once AWT is running.
    }
  }

  /** Sets the icon of a window in several sizes, from which the desktop chooses. */
  static void applyTo(Window window) {
    window.setIconImages(Artwork.WINDOW_ICONS);
  }

  /** Sets the icon of the taskbar or Dock where Java supports that. Call it after AWT has started. */
  static void installTaskbarIcon() {
    try {
      if (Artwork.IMAGE != null && Taskbar.isTaskbarSupported()) {
        Taskbar taskbar = Taskbar.getTaskbar();
        if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) taskbar.setIconImage(Artwork.IMAGE);
      }
    } catch (UnsupportedOperationException | SecurityException ignored) {
      // The window icons cover desktops that provide no process-level icon API.
    }
  }

  /** Holds the images. They are loaded when this class is first used, and so not before AWT may start. */
  private static final class Artwork {
    private static final BufferedImage IMAGE = loadImage();
    private static final List<Image> WINDOW_ICONS = windowIcons();

    /** Returns the icon from the Hub's files, or {@code null} if it is missing or can't be read. */
    private static BufferedImage loadImage() {
      try (InputStream input = HubApplicationIcon.class.getResourceAsStream(ICON_RESOURCE)) {
        return input == null ? null : ImageIO.read(input);
      } catch (IOException ignored) {
        return null;
      }
    }

    /**
     * Returns the icon in the usual sizes from 16 to 256 pixels and in its own size. The list is empty without
     * an icon.
     */
    private static List<Image> windowIcons() {
      if (IMAGE == null) return List.of();
      List<Image> sizes = new ArrayList<>();
      for (int size : new int[] {16, 24, 32, 48, 64, 128, 256}) {
        sizes.add(IMAGE.getScaledInstance(size, size, Image.SCALE_AREA_AVERAGING));
      }
      sizes.add(IMAGE);
      return List.copyOf(sizes);
    }
  }
}
