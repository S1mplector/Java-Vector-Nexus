package com.jvn.core.vn;

/**
 * A background declared in a script: an id that the story uses, and the picture behind it. Instances don't
 * change.
 */
public class VnBackground {
  private final String id;
  private final String imagePath;

  /**
   * Creates a background.
   *
   * @param id name by which the story shows it
   * @param imagePath path of the picture; it isn't checked here
   */
  public VnBackground(String id, String imagePath) {
    this.id = id;
    this.imagePath = imagePath;
  }

  public String getId() { return id; }
  public String getImagePath() { return imagePath; }
}
