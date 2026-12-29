package com.jvn.web;

import com.jvn.core.engine.Engine;

/**
 * A game that runs in a web page, with access to its parts.
 *
 * <p>{@link WebLauncher} returns it after the start. Use it to show a scene through the engine and to replace
 * what is drawn in each frame. {@link #close()} stops the loop and gives up the canvas. It doesn't call
 * {@code stop} on the engine; do that separately if something in the engine has to be released.
 */
public final class WebRuntimeSession implements AutoCloseable {
  private final Engine engine;
  private final WebCanvasRenderSurface surface;
  private final WebRenderer renderer;
  private final WebGameLoop gameLoop;
  private boolean closed;

  /** Creates the session for a loop that is about to start. */
  WebRuntimeSession(
      Engine engine,
      WebCanvasRenderSurface surface,
      WebRenderer renderer,
      WebGameLoop gameLoop) {
    this.engine = engine;
    this.surface = surface;
    this.renderer = renderer;
    this.gameLoop = gameLoop;
  }

  /** Returns the engine of the game. */
  public Engine engine() {
    return engine;
  }

  /** Returns the canvas that the game draws on. */
  public WebCanvasRenderSurface surface() {
    return surface;
  }

  /** Returns the renderer for the canvas. */
  public WebRenderer renderer() {
    return renderer;
  }

  /** Returns the loop that updates and draws the game. */
  public WebGameLoop gameLoop() {
    return gameLoop;
  }

  /**
   * Sets what draws each frame, in place of the note that is shown at first. It runs after the engine was
   * updated.
   *
   * @throws IllegalStateException if the session was closed
   */
  public void setFrameRenderer(Runnable frameRenderer) {
    if (closed) throw new IllegalStateException("Web runtime session is closed");
    gameLoop.setFrameRenderer(frameRenderer);
  }

  /** Returns whether the game loop runs. It is always {@code false} after {@link #close()}. */
  public boolean isRunning() {
    return !closed && gameLoop.isRunning();
  }

  @Override
  public void close() {
    if (closed) return;
    closed = true;
    gameLoop.stop();
    surface.dispose();
  }
}
