package com.jvn.core.diagnostics;

/**
 * Per-frame draw call counter for the F3 performance HUD.
 *
 * <p>Distinguishes character-layer draws (sprite crossfades, per-layer expression
 * composites) from other scene draws (background, particles, audio visualizer),
 * so a heavy layered-character scene shows up distinctly from a heavy background/effects
 * scene. Call {@link #reset()} once at the start of each frame's render pass.</p>
 */
public final class DrawCallStats {

  private int characterLayerDraws = 0;
  private int otherDraws = 0;
  private int stageLightingRecomposites = 0;

  /** Sets all counters to zero for a new frame. */
  public void reset() {
    characterLayerDraws = 0;
    otherDraws = 0;
    stageLightingRecomposites = 0;
  }

  /** Counts a drawn character layer. */
  public void incrementCharacterLayer() {
    characterLayerDraws++;
  }

  /** Counts any other draw call. */
  public void incrementOther() {
    otherDraws++;
  }

  /** Count a stage-lighting cache miss — a full per-pixel relight of a character layer. */
  public void incrementStageLightingRecomposite() {
    stageLightingRecomposites++;
  }

  /** Returns how many character layers were drawn since the last reset. */
  public int getCharacterLayerDraws() { return characterLayerDraws; }
  /** Returns how many other draw calls there were since the last reset. */
  public int getOtherDraws() { return otherDraws; }
  /** Returns the number of all draw calls since the last reset. */
  public int getTotalDraws() { return characterLayerDraws + otherDraws; }
  /** Returns how often stage lighting was calculated again since the last reset. */
  public int getStageLightingRecomposites() { return stageLightingRecomposites; }
}
