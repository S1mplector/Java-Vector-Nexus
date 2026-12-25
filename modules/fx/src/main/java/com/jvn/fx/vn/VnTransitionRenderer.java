package com.jvn.fx.vn;

import java.util.function.Function;

import com.jvn.core.vn.VnBackground;
import com.jvn.core.vn.VnState;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/** Draws scene transitions and the screen flash. */
final class VnTransitionRenderer {
  private final GraphicsContext gc;
  private final Function<String, Image> loadBackground;

  VnTransitionRenderer(GraphicsContext gc, Function<String, Image> loadBackground) {
    this.gc = gc;
    this.loadBackground = loadBackground;
  }

  void renderSlide(VnBackground prev, VnBackground cur, float progress, double width, double height, boolean left, String fontFamily) {
    double p = Math.max(0, Math.min(1, progress));
    double offset = width * p;
    double prevX = left ? -offset : offset;
    double curX = left ? (width - offset) : (-width + offset);
    if (prev != null || cur != null) {
      drawBackgroundAt(prev, prevX, 0, width, height, fontFamily);
      drawBackgroundAt(cur, curX, 0, width, height, fontFamily);
    }
  }

  void renderWipe(VnBackground prev, VnBackground cur, float progress, double width, double height, String fontFamily) {
    drawBackgroundAt(prev, 0, 0, width, height, fontFamily);
    if (cur != null) {
      double p = Math.max(0, Math.min(1, progress));
      double wipeW = width * p;
      gc.save();
      gc.beginPath();
      gc.rect(0, 0, wipeW, height);
      gc.closePath();
      gc.clip();
      drawBackgroundAt(cur, 0, 0, width, height, fontFamily);
      gc.restore();
    }
  }

  void renderCrossfade(VnBackground prev, VnBackground cur, float progress, double width, double height) {
    double alphaCur = Math.max(0, Math.min(1, progress));
    double alphaPrev = 1.0 - alphaCur;
    if (prev != null) {
      Image imgPrev = loadBackground.apply(prev.getImagePath());
      if (imgPrev != null) {
        gc.setGlobalAlpha(alphaPrev);
        gc.drawImage(imgPrev, 0, 0, width, height);
      }
    }
    if (cur != null) {
      Image imgCur = loadBackground.apply(cur.getImagePath());
      if (imgCur != null) {
        gc.setGlobalAlpha(alphaCur);
        gc.drawImage(imgCur, 0, 0, width, height);
      }
    }
    gc.setGlobalAlpha(1.0);
  }

  void renderOverlay(VnState state, double width, double height) {
    if (state.getActiveTransition() == null) return;
    float progress = state.getTransitionProgress();
    var transitionType = state.getActiveTransition().getType();
    
    switch (transitionType) {
      case FADE -> {
        // Fade effect: black overlay with opacity based on progress
        double opacity = 1.0 - progress; // Fade out from 1.0 to 0.0
        gc.setFill(Color.rgb(0, 0, 0, opacity));
        gc.fillRect(0, 0, width, height);
      }
      case DISSOLVE -> {
        // Dissolve: smoother fade with easing
        double eased = easeInOutQuad(progress);
        double opacity = 1.0 - eased;
        gc.setFill(Color.rgb(0, 0, 0, opacity * 0.85));
        gc.fillRect(0, 0, width, height);
      }
      case SLIDE_LEFT -> {
        // Slide from right: black panel slides off to left
        double eased = easeOutCubic(progress);
        double panelX = -width * eased;
        gc.setFill(Color.BLACK);
        gc.fillRect(panelX, 0, width, height);
      }
      case SLIDE_RIGHT -> {
        // Slide from left: black panel slides off to right
        double eased = easeOutCubic(progress);
        double panelX = width * (1.0 - eased) - width;
        gc.setFill(Color.BLACK);
        gc.fillRect(width - panelX - width, 0, width, height);
      }
      case WIPE -> {
        // Horizontal wipe: black rectangle shrinks from left to right
        double eased = easeInOutQuad(progress);
        double wipeWidth = width * (1.0 - eased);
        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, wipeWidth, height);
      }
      case PIXELATE -> {
        // Pixelate: black overlay with decreasing mosaic-like opacity
        double eased = easeInOutQuad(progress);
        double opacity = 1.0 - eased;
        int blockSize = Math.max(2, (int) (40 * (1.0 - eased)));
        gc.setFill(Color.rgb(0, 0, 0, Math.max(0, Math.min(1, opacity * 0.8))));
        for (int bx = 0; bx < width; bx += blockSize * 2) {
          for (int by = 0; by < height; by += blockSize * 2) {
            gc.fillRect(bx, by, blockSize, blockSize);
          }
        }
      }
      case BLINDS -> {
        // Horizontal blinds closing/opening
        double eased = easeInOutQuad(progress);
        int slats = 12;
        double slatH = height / slats;
        double slatVisible = slatH * (1.0 - eased);
        gc.setFill(Color.BLACK);
        for (int i = 0; i < slats; i++) {
          gc.fillRect(0, i * slatH, width, slatVisible);
        }
      }
      case IRIS_IN -> {
        // Circular iris opening from center
        double eased = easeOutCubic(progress);
        double maxRadius = Math.hypot(width / 2, height / 2);
        double radius = maxRadius * eased;
        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, width, height);
        gc.save();
        gc.beginPath();
        gc.arc(width / 2, height / 2, radius, radius, 0, 360);
        gc.closePath();
        gc.clip();
        gc.clearRect(0, 0, width, height);
        gc.restore();
      }
      case IRIS_OUT -> {
        // Circular iris closing to center
        double eased = easeOutCubic(progress);
        double maxRadius = Math.hypot(width / 2, height / 2);
        double radius = maxRadius * (1.0 - eased);
        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, width, height);
        gc.save();
        gc.beginPath();
        gc.arc(width / 2, height / 2, radius, radius, 0, 360);
        gc.closePath();
        gc.clip();
        gc.clearRect(0, 0, width, height);
        gc.restore();
      }
      case CROSSFADE -> {
        // Crossfade is handled separately in render() for backgrounds
      }
      case NONE -> {
        // No visual effect
      }
    }
  }

  void renderFlash(VnState state, double width, double height) {
    float alpha = state.getFlashAlpha();
    if (alpha <= 0.001f) return;
    float r = state.getFlashR();
    float g = state.getFlashG();
    float b = state.getFlashB();
    gc.setFill(Color.color(r, g, b, Math.min(1f, alpha)));
    gc.fillRect(0, 0, width, height);
  }

  private void drawBackgroundAt(VnBackground background, double x, double y, double width, double height, String fontFamily) {
    if (background == null) {
      gc.setFill(Color.DARKSLATEGRAY);
      gc.fillRect(x, y, width, height);
      return;
    }
    Image img = loadBackground.apply(background.getImagePath());
    if (img != null) {
      gc.drawImage(img, x, y, width, height);
    } else {
      gc.setFill(Color.DARKSLATEGRAY);
      gc.fillRect(x, y, width, height);
      gc.setFill(Color.WHITE);
      gc.setFont(Font.font(fontFamily, FontWeight.BOLD, 22));
      gc.fillText("No Background Image", x + 20, y + 40);
    }
  }

  private static double easeInOutQuad(double t) {
    return t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2;
  }

  private static double easeOutCubic(double t) {
    return 1 - Math.pow(1 - t, 3);
  }
}
