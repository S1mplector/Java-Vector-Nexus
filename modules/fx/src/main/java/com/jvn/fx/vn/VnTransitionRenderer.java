package com.jvn.fx.vn;

import java.util.Objects;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jvn.core.vn.VnBackground;
import com.jvn.core.vn.VnState;
import com.jvn.fx.ui.CanvasClips;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.shape.FillRule;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * Draws scene transitions and the screen flash.
 *
 * <p>There are two kinds of transitions. Some draw the old and the new background themselves: crossfade, slide,
 * wipe and mask. The others, such as fades and blinds, cover the scene with black shapes that gradually
 * disappear, see {@link #renderOverlay}. {@link VnRenderer} decides which of them a frame needs. Progress
 * always runs from 0 to 1.
 */
final class VnTransitionRenderer {
  private static final Logger log = LoggerFactory.getLogger(VnTransitionRenderer.class);

  private final GraphicsContext gc;
  private final Function<String, Image> loadBackground;
  private VnMaskReveal maskReveal;
  private String reportedMask;

  /**
   * Creates a renderer.
   *
   * @param gc context to draw on
   * @param loadBackground loads a picture by its path. It may return {@code null} or one that is still loading.
   */
  VnTransitionRenderer(GraphicsContext gc, Function<String, Image> loadBackground) {
    this.gc = gc;
    this.loadBackground = loadBackground;
  }

  /**
   * Draws one background pushing the other out of the scene.
   *
   * @param prev old background, or {@code null} for a gray area
   * @param cur new background, or {@code null} for a gray area
   * @param progress progress of the transition
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   * @param left whether the backgrounds move to the left; otherwise to the right
   * @param fontFamily font for the note that a picture is missing
   */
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

  /**
   * Draws the new background over the old one, uncovering it from the left edge.
   *
   * @param prev old background, or {@code null} for a gray area
   * @param cur new background, or {@code null} to keep the old one
   * @param progress progress of the transition
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   * @param fontFamily font for the note that a picture is missing
   */
  void renderWipe(VnBackground prev, VnBackground cur, float progress, double width, double height, String fontFamily) {
    drawBackgroundAt(prev, 0, 0, width, height, fontFamily);
    if (cur != null) {
      double p = Math.max(0, Math.min(1, progress));
      double wipeW = width * p;
      // JavaFX ignores an empty clip, which would show the whole new scene.
      if (wipeW < 1) return;
      gc.save();
      CanvasClips.clipRect(gc, 0, 0, wipeW, height);
      drawBackgroundAt(cur, 0, 0, width, height, fontFamily);
      gc.restore();
    }
  }

  /**
   * Fades the new background in over the old one. If there is no new picture, the old one fades out instead.
   * Missing pictures are left out.
   *
   * @param prev old background, or {@code null}
   * @param cur new background, or {@code null}
   * @param progress progress of the transition
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   */
  void renderCrossfade(VnBackground prev, VnBackground cur, float progress, double width, double height) {
    double alphaCur = Math.max(0, Math.min(1, progress));
    Image imgCur = cur == null ? null : loadBackground.apply(cur.getImagePath());
    // The new image covers the old one more and more. Fading both would darken the scene halfway.
    double alphaPrev = imgCur == null ? 1.0 - alphaCur : 1.0;
    if (prev != null) {
      Image imgPrev = loadBackground.apply(prev.getImagePath());
      if (imgPrev != null) {
        gc.setGlobalAlpha(alphaPrev);
        gc.drawImage(imgPrev, 0, 0, width, height);
      }
    }
    if (imgCur != null) {
      gc.setGlobalAlpha(alphaCur);
      gc.drawImage(imgCur, 0, 0, width, height);
    }
    gc.setGlobalAlpha(1.0);
  }

  /**
   * Reveals the new background where the mask is white first and where it is black last.
   *
   * <p>If the mask can't be loaded, a crossfade is drawn and the log says so once. While pictures are still
   * loading, the old background stays.
   *
   * @param prev old background, or {@code null} for a gray area
   * @param cur new background, or {@code null} to keep the old one
   * @param maskPath path of the grayscale picture
   * @param progress progress of the transition
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   * @param fontFamily font for the note that a picture is missing
   */
  void renderMask(VnBackground prev, VnBackground cur, String maskPath, float progress,
                  double width, double height, String fontFamily) {
    Image image = cur == null ? null : loadBackground.apply(cur.getImagePath());
    Image mask = loadBackground.apply(maskPath);
    if (mask == null || mask.isError()) {
      if (!Objects.equals(maskPath, reportedMask)) {
        reportedMask = maskPath;
        log.warn("Transition mask could not be loaded, using a crossfade instead: {}", maskPath);
      }
      renderCrossfade(prev, cur, progress, width, height);
      return;
    }
    drawBackgroundAt(prev, 0, 0, width, height, fontFamily);
    if (cur == null) return;
    if (image == null || image.isError()) {
      if (progress >= 0.5f) drawBackgroundAt(cur, 0, 0, width, height, fontFamily);
      return;
    }
    // Images load in the background; keep the old scene until both are ready.
    if (mask.getProgress() < 1.0 || image.getProgress() < 1.0) return;
    if (maskReveal == null || !maskReveal.isFor(image, mask)) maskReveal = new VnMaskReveal(image, mask);
    gc.drawImage(maskReveal.frame(progress), 0, 0, width, height);
  }

  /** Frees the images kept for the last mask transition. Call this when no such transition is running. */
  void clearCache() {
    maskReveal = null;
    reportedMask = null;
  }

  /**
   * Draws the black shapes of transitions that work on the finished background. For transitions that draw both
   * backgrounds themselves, call this only if there is just one background; slides and wipes then move a black
   * panel away. Crossfade and mask draw nothing here.
   *
   * @param state current state with the transition; without one, nothing is drawn
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   */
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
        drawIris(easeOutCubic(progress), width, height);
      }
      case IRIS_OUT -> {
        // Circular iris closing to center
        drawIris(1.0 - easeOutCubic(progress), width, height);
      }
      case CROSSFADE -> {
        // Crossfade is handled separately in render() for backgrounds
      }
      case MASK -> {
        // Drawn by renderMask
      }
      case NONE -> {
        // No visual effect
      }
    }
  }

  /**
   * Covers the scene with the color of a screen flash, as strong as it is at the moment.
   *
   * @param state current state with color and opacity of the flash
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   */
  void renderFlash(VnState state, double width, double height) {
    float alpha = state.getFlashAlpha();
    if (alpha <= 0.001f) return;
    float r = state.getFlashR();
    float g = state.getFlashG();
    float b = state.getFlashB();
    gc.setFill(Color.color(r, g, b, Math.min(1f, alpha)));
    gc.fillRect(0, 0, width, height);
  }

  /**
   * Covers everything outside a centered circle.
   *
   * @param openness size of the circle, from 0 for a black scene to 1, where the circle reaches the corners
   */
  private void drawIris(double openness, double width, double height) {
    double radius = Math.hypot(width / 2, height / 2) * openness;
    gc.save();
    gc.setFill(Color.BLACK);
    gc.setFillRule(FillRule.EVEN_ODD);
    gc.beginPath();
    gc.rect(0, 0, width, height);
    if (radius > 0) {
      gc.moveTo(width / 2 + radius, height / 2);
      gc.arc(width / 2, height / 2, radius, radius, 0, 360);
      gc.closePath();
    }
    gc.fill();
    gc.restore();
  }

  /**
   * Draws a background at any place, stretched to the size. A missing one is replaced by a gray area, and a
   * missing picture also by a note.
   *
   * @param background background to draw, or {@code null}
   * @param x left edge in pixels
   * @param y top edge in pixels
   * @param width width in pixels
   * @param height height in pixels
   * @param fontFamily font of the note
   */
  void drawBackgroundAt(VnBackground background, double x, double y, double width, double height, String fontFamily) {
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

  /** Makes a movement start and end slowly. */
  private static double easeInOutQuad(double t) {
    return t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2;
  }

  /** Makes a movement start fast and end slowly. */
  private static double easeOutCubic(double t) {
    return 1 - Math.pow(1 - t, 3);
  }
}
