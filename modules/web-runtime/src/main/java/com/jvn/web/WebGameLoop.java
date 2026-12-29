package com.jvn.web;

import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.teavm.jso.browser.AnimationFrameCallback;
import org.teavm.jso.browser.Window;

import com.jvn.core.engine.Engine;
import com.jvn.render.RenderSurface;

/**
 * Updates and draws the game each time the browser is about to redraw the page.
 *
 * <p>A web page has only one thread, so the loop never waits. It asks the browser for the next frame and
 * returns. The browser decides how often frames come, usually as often as the display refreshes and less or not
 * at all while the page is in the background. The whole time in between is passed to the engine with the next
 * frame.
 *
 * <p>An exception in one frame is logged and the next frame still runs. The loop ends when it is stopped or its
 * surface becomes invalid.
 */
public class WebGameLoop {
  private static final Logger log = LoggerFactory.getLogger(WebGameLoop.class);

  private final Engine engine;
  private final RenderSurface surface;
  private final AnimationFrameScheduler scheduler;
  private double lastFrameTimestampMs = -1.0;
  private Runnable frameRenderer;
  private boolean running;

  /** Creates a stopped loop that uses the browser's animation frames. */
  public WebGameLoop(Engine engine, RenderSurface surface) {
    this(engine, surface, callback -> Window.requestAnimationFrame(callback));
  }

  /** Creates a stopped loop with another source of frames, which lets tests run frames without a browser. */
  WebGameLoop(
      Engine engine,
      RenderSurface surface,
      AnimationFrameScheduler scheduler) {
    this.engine = Objects.requireNonNull(engine, "engine");
    this.surface = Objects.requireNonNull(surface, "surface");
    this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    this.frameRenderer = () -> {};
  }

  /** Set the drawing callback invoked after each engine update. */
  public void setFrameRenderer(Runnable frameRenderer) {
    this.frameRenderer = Objects.requireNonNull(frameRenderer, "frameRenderer");
  }

  /** Start the game loop on requestAnimationFrame. */
  public void start() {
    if (running) return;
    running = true;
    lastFrameTimestampMs = -1.0;
    log.info("Starting web game loop");
    scheduleNextFrame();
  }

  /**
   * Stop the game loop.
   */
  public void stop() {
    if (!running) return;
    running = false;
    log.info("Stopping web game loop");
  }

  /** @return whether this loop is currently scheduling frames */
  public boolean isRunning() {
    return running;
  }

  /** Asks for one more frame unless the loop was stopped. */
  private void scheduleNextFrame() {
    if (!running) return;
    scheduler.request(this::onFrame);
  }

  /**
   * Updates the engine, draws the frame and asks for the next one. The first frame counts as 16 milliseconds.
   *
   * @param timestamp time of the frame in milliseconds, given by the browser
   */
  private void onFrame(double timestamp) {
    if (!running) return;
    if (!surface.isValid()) {
      running = false;
      return;
    }

    long deltaMs = lastFrameTimestampMs >= 0.0
        ? Math.max(0L, Math.round(timestamp - lastFrameTimestampMs))
        : 16L;
    lastFrameTimestampMs = timestamp;

    try {
      engine.update(deltaMs);
      frameRenderer.run();
      surface.present();
    } catch (Exception e) {
      log.error("Error in game loop", e);
    }

    // Schedule next frame
    scheduleNextFrame();
  }

  /** Where the loop gets its frames from. */
  @FunctionalInterface
  interface AnimationFrameScheduler {
    /** Asks for a single call when the next frame is due. */
    void request(AnimationFrameCallback callback);
  }
}
