package com.jvn.fx.menu;

import java.io.File;

import com.jvn.core.assets.BoundedImageCache;
import com.jvn.fx.FxImageMemory;

import javafx.scene.image.Image;

/**
 * Loads and keeps the pictures that belong to saves. A picture is read again only when its file changes, for example
 * because the player overwrote the save. For use on the JavaFX thread only.
 */
final class SavePreviewImages {
  /** Enough for a page of 16 pictures in full HD. They are as large as the game's window was when saving. */
  private static final long BUDGET_BYTES = 128L * 1024L * 1024L;

  private record Preview(Image image, long lastModified, long length) {
    boolean isFrom(File file) {
      return lastModified == file.lastModified() && length == file.length();
    }
  }

  private final BoundedImageCache<Preview> previews =
      new BoundedImageCache<>(64, BUDGET_BYTES, preview -> FxImageMemory.estimatedBytes(preview.image()));
  private String selectedPath;
  private Preview selected;

  /**
   * Returns the picture in a file. If the file is damaged, {@link Image#isError()} is true for the result.
   *
   * @param file an existing file
   */
  Image load(File file) {
    return find(file).image();
  }

  /** Like {@link #load}, but the picture stays loaded even if it alone is larger than the budget. */
  Image loadSelected(File file) {
    String path = file.getAbsolutePath();
    if (!path.equals(selectedPath) || !selected.isFrom(file)) {
      selected = find(file);
      selectedPath = path;
    }
    return selected.image();
  }

  private Preview find(File file) {
    String path = file.getAbsolutePath();
    Preview preview = previews.get(path);
    if (preview == null || !preview.isFrom(file)) {
      // Read the time before the picture, so that a change in between is noticed on the next frame.
      long lastModified = file.lastModified();
      long length = file.length();
      preview = new Preview(new Image(file.toURI().toString()), lastModified, length);
      previews.put(path, preview);
    }
    return preview;
  }

  /** Drops all pictures. */
  void clear() {
    previews.clear();
    selectedPath = null;
    selected = null;
  }
}
