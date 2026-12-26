package com.jvn.core.vn;

/** Tells a story how to continue after an external command. */
public class VnInteropResult {
  private final boolean advance;
  private final boolean continueProcessing;

  private VnInteropResult(boolean advance, boolean continueProcessing) {
    this.advance = advance;
    this.continueProcessing = continueProcessing;
  }
  public boolean shouldAdvance() { return advance; }
  public boolean shouldContinueProcessing() { return continueProcessing; }

  /** The story goes on with the next step at once. */
  public static VnInteropResult advance() { return new VnInteropResult(true, true); }
  /** The story goes on at the current position, which the command has changed, for example with a jump. */
  public static VnInteropResult stay() { return new VnInteropResult(false, true); }
  /** The story stops here until something else moves it on. */
  public static VnInteropResult block() { return new VnInteropResult(false, false); }
}
