package com.jvn.editor.ui;

import java.io.File;

/** An image tool that the editor can dock as a side panel or show in full screen. */
public interface ImageToolPanel {
  /** Sets the project whose images the tool shows, or {@code null} for none. */
  void setProjectRoot(File projectRoot);
  /** Reads the project's images again. */
  void refreshCatalog();
  /** Sets what runs when the user asks to enter or leave full screen. */
  void setOnToggleFullscreen(Runnable handler);
  /** Tells the tool whether it is shown in full screen. */
  void setFullscreenActive(boolean active);
}
