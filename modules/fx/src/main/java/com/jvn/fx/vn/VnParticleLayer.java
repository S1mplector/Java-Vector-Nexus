package com.jvn.fx.vn;

import java.io.File;

import com.jvn.core.diagnostics.DrawCallStats;
import com.jvn.core.scene2d.ParticleEmitter2D;
import com.jvn.core.vn.VnParticleCommand;
import com.jvn.core.vn.VnParticlePresetLibrary;
import com.jvn.core.vn.VnState;
import com.jvn.fx.scene2d.FxBlitter2D;

import javafx.scene.canvas.GraphicsContext;

/**
 * Runs and draws the scene's active particle effect, such as rain or falling leaves.
 *
 * <p>The state only holds the command that started the effect. This class turns it into moving particles. When
 * the effect ends, no new particles appear, but those that exist finish their movement. The particles
 * themselves are not part of the state.
 */
final class VnParticleLayer {
  private final ParticleEmitter2D emitter = new ParticleEmitter2D();
  private final FxBlitter2D blitter;
  private final DrawCallStats drawCallStats;
  /** Command that the emitter is set up for, or {@code null} if it doesn't create particles. */
  private VnParticleCommand renderedCommand;
  private long lastFrameNanos;
  /** Depth of the effect among characters and other parts of the scene. */
  private int layer;
  private double configWidth;
  private double configHeight;

  /**
   * Creates a layer without particles.
   *
   * @param gc context to draw on
   * @param drawCallStats counts the drawing of the layer
   */
  VnParticleLayer(GraphicsContext gc, DrawCallStats drawCallStats) {
    this.blitter = new FxBlitter2D(gc);
    this.drawCallStats = drawCallStats;
    reset();
  }

  /** Sets the folder from which particle pictures are loaded, or {@code null} for the running game. */
  void setProjectRoot(File root) {
    blitter.clearCache();
    blitter.setProjectRoot(root);
  }

  /** Drops the particle pictures, so that changed files are read again. */
  void clearCache() {
    blitter.clearCache();
  }

  /** Returns the depth of the effect. Call {@link #prepare} first, which reads it from the command. */
  int layer() {
    return layer;
  }

  /** Removes all particles and the effect. If the state still has a command, {@link #prepare} starts it again. */
  void reset() {
    emitter.clear();
    emitter.setEmitting(false);
    emitter.setEmissionRate(0);
    renderedCommand = null;
    lastFrameNanos = 0L;
    layer = 100;
    configWidth = -1.0;
    configHeight = -1.0;
  }

  /**
   * Moves the particles to the current time. A new command, or another size of the scene, sets the effect up
   * again. An effect can ask to run ahead for some time, so that the scene doesn't start empty.
   *
   * <p>Particles follow the system's clock. After a pause of more than a quarter of a second, only this much
   * time counts, so that they don't jump.
   *
   * @param state current state, or {@code null}
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   * @param frozen whether the particles stay where they are, for a still picture
   * @return whether there is anything to draw
   */
  boolean prepare(VnState state, double width, double height, boolean frozen) {
    VnParticleCommand cmd = state == null ? null : state.getActiveParticleCommand();
    boolean sizeChanged = Math.abs(width - configWidth) > 0.5
        || Math.abs(height - configHeight) > 0.5;

    if (cmd == null && renderedCommand == null && emitter.getParticleCount() <= 0) {
      return false;
    }

    if (cmd != null && (cmd != renderedCommand || sizeChanged)) {
      VnParticlePresetLibrary.apply(emitter, cmd, width, height);
      if (cmd.getPrewarmMs() > 0L && emitter.getParticleCount() == 0) {
        long remaining = cmd.getPrewarmMs();
        while (remaining > 0L) {
          long step = Math.min(16L, remaining);
          emitter.update(step);
          remaining -= step;
        }
      }
      renderedCommand = cmd;
      layer = cmd.getLayer();
      configWidth = width;
      configHeight = height;
    } else if (cmd == null && renderedCommand != null) {
      emitter.setEmitting(false);
      renderedCommand = null;
    }

    long now = System.nanoTime();
    if (frozen) {
      lastFrameNanos = now;
      return cmd != null || emitter.getParticleCount() > 0;
    }
    long deltaMs = 16L;
    if (lastFrameNanos > 0L) {
      deltaMs = Math.max(0L, Math.min(250L, (now - lastFrameNanos) / 1_000_000L));
    }
    lastFrameNanos = now;
    emitter.update(deltaMs);

    return cmd != null || emitter.getParticleCount() > 0;
  }

  /**
   * Draws the particles where {@link #prepare} has moved them.
   *
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   */
  void render(double width, double height) {
    if (emitter.getParticleCount() <= 0 && renderedCommand == null) return;
    drawCallStats.incrementOther();
    blitter.setViewport(width, height);
    blitter.push();
    blitter.translate(emitter.getX(), emitter.getY());
    if (emitter.getRotationDeg() != 0.0) {
      blitter.rotateDeg(emitter.getRotationDeg());
    }
    if (emitter.getScaleX() != 1.0 || emitter.getScaleY() != 1.0) {
      blitter.scale(emitter.getScaleX(), emitter.getScaleY());
    }
    emitter.render(blitter);
    blitter.pop();
  }
}
