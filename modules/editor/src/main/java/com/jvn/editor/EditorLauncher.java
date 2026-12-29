package com.jvn.editor;

import java.awt.Toolkit;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/**
 * Starts the editor. On a Mac, name and icon for the Dock are set first, because the name can't be changed any
 * more once JavaFX is running. On other systems, this is the same as starting {@link EditorApp}.
 */
public final class EditorLauncher {
  /** Name shown in the Dock. */
  static final String NAME = "JVN Editor";
  /** Icon of the editor among its resources. */
  static final String ICON_RESOURCE = "/com/jvn/editor/images/jvn_editor_icon.png";

  private EditorLauncher() {}

  /**
   * Starts the editor and returns when it is closed.
   *
   * @param args command line, which is passed on to {@link EditorApp}
   */
  public static void main(String[] args) {
    if (isMacOs()) {
      System.setProperty("apple.awt.application.name", NAME);
      setMacIconPath();
      // Once Glass starts its own NSApplication, AWT can change the icon but not the Dock name.
      Toolkit.getDefaultToolkit();
    }
    EditorApp.main(args);
  }

  /** Returns whether the program runs on a Mac. */
  static boolean isMacOs() {
    return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("mac");
  }

  /**
   * Tells the system where the Dock icon is. It needs a file, so an icon inside a jar is copied to a temporary
   * one, which is deleted when the program ends. A failure is ignored, because the editor sets the icon again
   * later.
   */
  private static void setMacIconPath() {
    URL icon = EditorLauncher.class.getResource(ICON_RESOURCE);
    if (icon == null) return;
    try {
      Path iconPath;
      if ("file".equals(icon.getProtocol())) {
        iconPath = Path.of(icon.toURI());
      } else {
        iconPath = Files.createTempFile("jvn-editor-", ".png");
        iconPath.toFile().deleteOnExit();
        try (InputStream input = icon.openStream()) {
          Files.copy(input, iconPath, StandardCopyOption.REPLACE_EXISTING);
        }
      }
      System.setProperty("apple.awt.application.icon", iconPath.toString());
    } catch (IOException | URISyntaxException ignored) {
      // EditorApp applies the embedded image once JavaFX is running.
    }
  }
}
