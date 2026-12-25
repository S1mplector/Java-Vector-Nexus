package com.jvn.fx.vn;

import java.io.File;

import com.jvn.core.diagnostics.DrawCallStats;
import com.jvn.core.scene2d.ParticleEmitter2D;
import com.jvn.core.vn.VnParticleCommand;
import com.jvn.core.vn.VnParticlePresetLibrary;
import com.jvn.core.vn.VnState;
import com.jvn.fx.scene2d.FxBlitter2D;

import javafx.scene.canvas.GraphicsContext;

/** Runs and draws the scene's active particle effect. */
final class VnParticleLayer {
  private final ParticleEmitter2D emitter = new ParticleEmitter2D();
  private final FxBlitter2D blitter;
  private final DrawCallStats drawCallStats;
  private VnParticleCommand renderedCommand;
  private long lastFrameNanos;
  private int layer;
  private double configWidth;
  private double configHeight;

  VnParticleLayer(GraphicsContext gc, DrawCallStats drawCallStats) {
    this.blitter = new FxBlitter2D(gc);
    this.drawCallStats = drawCallStats;
    reset();
  }

  void setProjectRoot(File root) {
    blitter.clearCache();
    blitter.setProjectRoot(root);
  }

  void clearCache() {
    blitter.clearCache();
  }

  int layer() {
    return layer;
  }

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

  /** Advances the emitter for this frame; returns whether there is anything to draw. */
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
