package com.jvn.ios;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jvn.core.engine.Engine;
import com.jvn.render.RenderSurface;

/**
 * Updates the engine each time the iOS display is about to be redrawn.
 *
 * <p>This is part of the iOS scaffold, which can't run a game yet: the native methods that connect it to
 * {@code CADisplayLink} have no implementation, and nothing is drawn. The time spent paused would count as
 * elapsed time in the first update afterwards.
 */
public class IosGameLoop {
  private static final Logger log = LoggerFactory.getLogger(IosGameLoop.class);

  private final Engine engine;
  private final IosRenderer renderer;
  private final RenderSurface surface;
  private Object displayLink; // CADisplayLink
  private volatile boolean running = false;
  private volatile boolean paused = false;
  private long lastFrameTimeNs = 0;

  /** Creates a loop that isn't running yet. */
  public IosGameLoop(Engine engine, IosRenderer renderer, RenderSurface surface) {
    this.engine = engine;
    this.renderer = renderer;
    this.surface = surface;
  }

  /**
   * Start the game loop using CADisplayLink.
   */
  public void start() {
    if (running) return;
    running = true;
    displayLink = createDisplayLink(this::onFrame);
    log.info("iOS game loop started with CADisplayLink");
  }

  /**
   * Pause the game (app enters background).
   */
  public void pause() {
    paused = true;
    if (displayLink != null) {
      setDisplayLinkPausedNative(displayLink, true);
    }
    log.info("Game paused");
  }

  /**
   * Resume the game (app returns to foreground).
   */
  public void resume() {
    paused = false;
    if (displayLink != null) {
      setDisplayLinkPausedNative(displayLink, false);
    }
    log.info("Game resumed");
  }

  /**
   * Stop the game loop.
   */
  public void stop() {
    running = false;
    if (displayLink != null) {
      invalidateDisplayLinkNative(displayLink);
      displayLink = null;
    }
    log.info("iOS game loop stopped");
  }

  /**
   * Updates the engine with the time since the last frame, or 16 milliseconds for the first one. Nothing
   * happens while the loop is paused or its surface is invalid. An exception is logged.
   *
   * @param timestamp time of the frame in nanoseconds
   */
  private void onFrame(long timestamp) {
    if (!running || !surface.isValid()) {
      return;
    }

    if (paused) {
      return; // Skip update while paused, but don't stop the display link
    }

    try {
      // Calculate delta time in milliseconds
      // timestamp is in nanoseconds from a system baseline
      long currentTimeNs = timestamp;
      long deltaMs = lastFrameTimeNs > 0
          ? (currentTimeNs - lastFrameTimeNs) / 1_000_000
          : 16; // Default to ~60 FPS on first frame
      lastFrameTimeNs = currentTimeNs;

      // Update game engine
      engine.update(deltaMs);

      // Render frame (would trigger view's setNeedsDisplay -> drawRect)
      // surface.present();
    } catch (Exception e) {
      log.error("Error in iOS game loop", e);
    }
  }

  // iOS CADisplayLink bindings (via Multi-OS Engine)
  private static native Object createDisplayLink(FrameCallback callback) /*-{
    // Would use MOE reflection to create CADisplayLink and add to main run loop
    // The callback would be called on each display refresh (~60 Hz)
    return null;
  }-*/;

  /** Placeholder for pausing or continuing the display link. */
  private static native void setDisplayLinkPausedNative(Object displayLink, boolean paused) /*-{
    // Would set displayLink.paused = paused
  }-*/;

  /** Placeholder for ending the display link. */
  private static native void invalidateDisplayLinkNative(Object displayLink) /*-{
    // Would call [displayLink invalidate]
  }-*/;

  /** Receives a call for every frame of the display. */
  @FunctionalInterface
  interface FrameCallback {
    /**
     * Called when a frame is due.
     *
     * @param timestamp time of the frame in nanoseconds
     */
    void onFrame(long timestamp);
  }
}
