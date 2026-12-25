package com.jvn.fx.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.util.function.Consumer;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlendMode;
import javafx.scene.image.PixelReader;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class CanvasClipsFxTest {
  /** Red at the point after three frames that each draw something faint, then fill the clip with white. */
  private static double whiteAfterFaintDrawing(BlendMode blend, Consumer<GraphicsContext> clip) throws Exception {
    return FxToolkit.runFx(() -> {
      Canvas canvas = new Canvas(100, 100);
      GraphicsContext gc = canvas.getGraphicsContext2D();
      PixelReader pixels = null;
      for (int frame = 0; frame < 3; frame++) {
        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, 100, 100);
        gc.save();
        gc.setGlobalBlendMode(blend);
        gc.setGlobalAlpha(0.06);
        gc.setFill(Color.RED);
        gc.fillOval(80, 80, 9, 9);
        gc.restore();
        gc.save();
        clip.accept(gc);
        gc.setFill(Color.WHITE);
        gc.fillRect(0, 0, 100, 100);
        gc.restore();
        pixels = canvas.snapshot(null, null).getPixelReader();
      }
      assertEquals(0.0, pixels.getColor(70, 30).getRed(), 0.01, "the clip must still cut off drawing");
      return pixels.getColor(30, 30).getRed();
    });
  }

  private static void triangle(GraphicsContext gc) {
    gc.beginPath();
    gc.moveTo(10.3, 10.4);
    gc.lineTo(60.2, 10.4);
    gc.lineTo(10.3, 60.7);
    gc.closePath();
  }

  @Test
  void earlierFaintDrawingDoesNotFadeWhatIsDrawnInsideAClip() throws Exception {
    for (BlendMode blend : new BlendMode[] {BlendMode.SRC_OVER, BlendMode.ADD}) {
      assertEquals(1.0, whiteAfterFaintDrawing(blend, gc -> CanvasClips.clipRect(gc, 10.3, 10.4, 50.2, 50.7)), 0.01,
          "rectangle after " + blend);
      assertEquals(1.0, whiteAfterFaintDrawing(blend, gc -> {
        triangle(gc);
        CanvasClips.clipPath(gc);
      }), 0.01, "polygon after " + blend);
      assertEquals(1.0, whiteAfterFaintDrawing(blend, gc -> {
        gc.translate(30, 30);
        gc.rotate(10);
        CanvasClips.clipRect(gc, -15, -15, 30, 30);
        gc.rotate(-10);
        gc.translate(-30, -30);
      }), 0.01, "rotated rectangle after " + blend);
    }
  }

  @Test
  void clippingLeavesUncoveredPixelsAndDrawingSettingsAlone() throws Exception {
    FxToolkit.runFx(() -> {
      Canvas canvas = new Canvas(100, 100);
      GraphicsContext gc = canvas.getGraphicsContext2D();
      gc.setGlobalAlpha(0.5);
      gc.setFill(Color.RED);
      gc.translate(5, 5);
      triangle(gc);
      CanvasClips.clipPath(gc);
      CanvasClips.clipRect(gc, 0, 0, 40, 40);
      assertEquals(0.5, gc.getGlobalAlpha());
      assertEquals(Color.RED, gc.getFill());
      assertEquals(BlendMode.SRC_OVER, gc.getGlobalBlendMode());
      assertEquals(5, gc.getTransform().getTx());
      var parameters = new javafx.scene.SnapshotParameters();
      parameters.setFill(Color.TRANSPARENT);
      var pixels = canvas.snapshot(parameters, null).getPixelReader();
      for (int x = 0; x < 100; x++) for (int y = 0; y < 100; y++) assertEquals(0, pixels.getArgb(x, y));
    });
  }

  @Test
  void rectanglesFollowScaleAndPositionAndAreNeverEmpty() throws Exception {
    FxToolkit.runFx(() -> {
      Canvas canvas = new Canvas(100, 100);
      GraphicsContext gc = canvas.getGraphicsContext2D();
      gc.save();
      gc.translate(10, 20);
      gc.scale(2, 2);
      CanvasClips.clipRect(gc, 0, 0, 10, 5);
      gc.setFill(Color.BLACK);
      gc.fillRect(-50, -50, 200, 200);
      gc.restore();
      gc.save();
      CanvasClips.clipRect(gc, 60, 60, 0.2, 10);
      gc.fillRect(0, 0, 100, 100);
      gc.restore();
      var pixels = canvas.snapshot(null, null).getPixelReader();
      assertTrue(pixels.getColor(10, 20).getRed() < 0.01 && pixels.getColor(29, 29).getRed() < 0.01);
      assertTrue(pixels.getColor(9, 20).getRed() > 0.99 && pixels.getColor(30, 29).getRed() > 0.99
          && pixels.getColor(29, 30).getRed() > 0.99);
      assertTrue(pixels.getColor(50, 65).getRed() > 0.99, "a tiny clip must not let everything through");
    });
  }
}
