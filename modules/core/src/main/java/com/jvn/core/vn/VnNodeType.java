package com.jvn.core.vn;

/**
 * The kinds of steps in a story. {@link VnNode} describes which of its values each kind uses, and
 * {@link VnScene} carries the steps out.
 *
 * <p>Most steps take no time, so the story goes on to the next one at once. It only stops for steps that wait
 * for the player, take some time or end the story.
 *
 * <p>Saves recognize steps by the position of their type in this list. Add new types at the end, and keep the total at
 * 32 or fewer.
 */
public enum VnNodeType {
  // Interactive nodes (require player input or wait)
  DIALOGUE,      // Display dialogue text
  CHOICE,        // Present choices to the player

  // Scene control
  BACKGROUND,    // Change background
  TRANSITION,    // Scene transition effect

  // Character control
  SHOW,          // Show a character at a position
  HIDE,          // Hide a character
  MOVE,          // Move a character to a position with optional easing
  GROUP,         // Group/parenting a character dynamically

  // Flow control
  JUMP,          // Jump to a label
  CALL,          // Call a subroutine label (pushes return address)
  RETURN,        // Return from subroutine call

  // Timing
  WAIT,          // Wait for a duration

  // Audio
  AUDIO,         // Play/stop/fade audio (BGM/SFX/Voice)

  // External integration
  EXTERNAL,      // External interop call (jes/java/custom)

  // Effects
  PARTICLE,      // Start/stop particle effects (snow, rain, etc.)

  // Terminal
  END;           // End of scenario

  /**
   * Returns whether the story stops at this step until the player does something, that is, at a line or a
   * choice.
   */
  public boolean isInteractive() {
    return this == DIALOGUE || this == CHOICE;
  }

  /**
   * Returns whether the step takes no time, so that the story goes on at once. {@link #EXTERNAL} isn't
   * included, because its result decides about that. {@link #GROUP} isn't included either, although it takes no
   * time.
   */
  public boolean isInstant() {
    return this == BACKGROUND || this == SHOW || this == HIDE || this == MOVE ||
           this == JUMP || this == CALL || this == RETURN || this == AUDIO ||
           this == PARTICLE;
  }

  /** Returns whether the step holds the story up for some time, that is, a pause or a transition. */
  public boolean isBlocking() {
    return this == WAIT || this == TRANSITION;
  }
}
