package com.jvn.core.vn;

/**
 * A visual effect with which one background or view changes to another. The story waits until it is over.
 * Instances don't change.
 */
public class VnTransition {
  private final TransitionType type;
  private final long durationMs;
  private final String targetBackgroundId;
  private final String maskAssetPath;

  private VnTransition(Builder builder) {
    this.type = builder.type;
    this.durationMs = builder.durationMs;
    this.targetBackgroundId = builder.targetBackgroundId;
    this.maskAssetPath = builder.maskAssetPath;
  }

  public TransitionType getType() { return type; }
  /** Returns the duration in milliseconds. */
  public long getDurationMs() { return durationMs; }
  /** Returns the background to change to, or {@code null} to keep the current one. */
  public String getTargetBackgroundId() { return targetBackgroundId; }
  /** Returns the picture that controls the course of a {@link TransitionType#MASK} transition, or {@code null}. */
  public String getMaskAssetPath() { return maskAssetPath; }

  /** Starts a transition of the given type that takes 500 milliseconds and keeps the background. */
  public static Builder builder(TransitionType type) { return new Builder(type); }

  /** Collects the settings of a transition, which takes 500 ms by default. */
  public static class Builder {
    private final TransitionType type;
    private long durationMs = 500;
    private String targetBackgroundId;
    private String maskAssetPath;

    private Builder(TransitionType type) { this.type = type; }

    /** Sets the duration in milliseconds. The default is 500. */
    public Builder durationMs(long ms) { this.durationMs = ms; return this; }
    /** Sets the background to change to, or {@code null} to keep the current one. */
    public Builder targetBackgroundId(String id) { this.targetBackgroundId = id; return this; }
    /**
     * Sets the picture for a {@link TransitionType#MASK} transition. The new background appears first where it
     * is white and last where it is black.
     */
    public Builder maskAssetPath(String path) { this.maskAssetPath = path; return this; }
    public VnTransition build() { return new VnTransition(this); }
  }

  /** The visual effect of a transition. */
  public enum TransitionType {
    /** No visible effect; the background changes at once. */
    NONE,
    /** The new view appears out of black. */
    FADE,
    /** Like {@link #FADE}, but it starts less dark and changes more smoothly. */
    DISSOLVE,
    /** The new background appears gradually over the old one. */
    CROSSFADE,
    /** The new background pushes the old one out to the left. */
    SLIDE_LEFT,
    /** The new background pushes the old one out to the right. */
    SLIDE_RIGHT,
    /** The new background is uncovered from the left edge. */
    WIPE,
    /** Dark blocks cover the view and disappear. */
    PIXELATE,
    /** Black horizontal stripes cover the view and become narrower. */
    BLINDS,
    /** A round opening in black grows from the center. */
    IRIS_IN,
    /** A round opening in black shrinks towards the center. */
    IRIS_OUT,
    /** A picture decides where the new background appears first. */
    MASK
  }
}
