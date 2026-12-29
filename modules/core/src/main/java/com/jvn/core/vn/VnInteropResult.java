package com.jvn.core.vn;

/**
 * Tells a story how to continue after an external command. There are three possible results, each with its own
 * method: {@link #advance}, {@link #stay} and {@link #block}.
 */
public class VnInteropResult {
  /** Whether the story's position moves to the next step. */
  private final boolean advance;
  /** Whether the story carries out the step at its position right away. */
  private final boolean continueProcessing;

  /**
   * Creates a result.
   *
   * @param advance whether to move to the next step
   * @param continueProcessing whether to carry out the following steps at once
   */
  private VnInteropResult(boolean advance, boolean continueProcessing) {
    this.advance = advance;
    this.continueProcessing = continueProcessing;
  }
  /** Returns whether the story moves on to the step after the command. */
  public boolean shouldAdvance() { return advance; }
  /** Returns whether the story goes on at once. If not, it stops until the player or something else moves it on. */
  public boolean shouldContinueProcessing() { return continueProcessing; }

  /** The story goes on with the next step at once. This is the usual result. */
  public static VnInteropResult advance() { return new VnInteropResult(true, true); }
  /**
   * The story goes on at once, but at the position to which the command has moved it, for example with a jump.
   * If the command leaves the position as it is, the story would carry it out again.
   */
  public static VnInteropResult stay() { return new VnInteropResult(false, true); }
  /**
   * The story stops at this command until something else moves it on. Use this for commands that take time,
   * such as another scene on top of the story.
   */
  public static VnInteropResult block() { return new VnInteropResult(false, false); }
}
